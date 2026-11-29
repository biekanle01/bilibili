package com.example.backend.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.backend.common.AvatarReviewStatus;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.ImageSanitizer;
import com.example.backend.common.ImageTypeDetector;
import com.example.backend.common.ProfileValidation;
import com.example.backend.common.SensitiveWordChecker;
import com.example.backend.dto.UpdateProfileRequest;
import com.example.backend.entity.User;
import com.example.backend.entity.UserAvatarHistory;
import com.example.backend.mapper.UserAvatarHistoryMapper;
import com.example.backend.mapper.UserMapper;
import com.example.backend.service.AvatarHistoryService;
import com.example.backend.service.AvatarReviewService;
import com.example.backend.service.ProfileService;
import com.example.backend.storage.AvatarUrlResolver;
import com.example.backend.storage.StorageService;
import com.example.backend.storage.StoredObject;
import com.example.backend.vo.AvatarUploadVO;
import com.example.backend.vo.NicknameAvailabilityVO;
import com.example.backend.vo.UserProfileVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * 个人资料实现：昵称规范化与唯一性、乐观锁版本控制、头像安全校验 / 审核 / 历史。
 */
@Slf4j
@Service
public class ProfileServiceImpl implements ProfileService {

    private static final List<String> EDITABLE_FIELDS = List.of("nickname", "avatarUrl", "bio");
    private static final String NICKNAME_TAKEN_MESSAGE = "nickname: 昵称已被占用";
    private static final String NICKNAME_SENSITIVE_MESSAGE = "nickname: 昵称包含敏感词";
    private static final String VERSION_CONFLICT_MESSAGE = "资料已在其他页面更新，请刷新后重试";
    private static final String EMPTY_FILE_MESSAGE = "file: 头像文件不能为空";
    private static final String UNAUTHORIZED_MESSAGE = "未登录或登录已过期";
    private static final String INVALID_FORMAT = "INVALID_FORMAT";
    private static final String SENSITIVE = "SENSITIVE";
    private static final String TAKEN = "TAKEN";

    private final UserMapper userMapper;
    private final SensitiveWordChecker sensitiveWordChecker;
    private final StorageService storageService;
    private final AvatarUrlResolver avatarUrlResolver;
    private final AvatarReviewService avatarReviewService;
    private final AvatarHistoryService avatarHistoryService;
    private final UserAvatarHistoryMapper avatarHistoryMapper;
    private final long maxAvatarSizeBytes;

    public ProfileServiceImpl(UserMapper userMapper,
                              SensitiveWordChecker sensitiveWordChecker,
                              StorageService storageService,
                              AvatarUrlResolver avatarUrlResolver,
                              AvatarReviewService avatarReviewService,
                              AvatarHistoryService avatarHistoryService,
                              UserAvatarHistoryMapper avatarHistoryMapper,
                              @Value("${app.profile.avatar.max-size-bytes:5242880}") long maxAvatarSizeBytes) {
        this.userMapper = userMapper;
        this.sensitiveWordChecker = sensitiveWordChecker;
        this.storageService = storageService;
        this.avatarUrlResolver = avatarUrlResolver;
        this.avatarReviewService = avatarReviewService;
        this.avatarHistoryService = avatarHistoryService;
        this.avatarHistoryMapper = avatarHistoryMapper;
        this.maxAvatarSizeBytes = maxAvatarSizeBytes;
    }

    @Override
    public UserProfileVO getProfile(long userId) {
        return toVO(requireUser(userId));
    }

    @Override
    @Transactional
    public UserProfileVO updateProfile(long userId, UpdateProfileRequest request) {
        User user = requireUser(userId);
        String nickname = ProfileValidation.requireValidNickname(request.nickname());
        String normalized = ProfileValidation.requireValidNormalized(nickname);
        if (sensitiveWordChecker.contains(normalized)) {
            throw new BusinessException(ErrorCode.NICKNAME_SENSITIVE, NICKNAME_SENSITIVE_MESSAGE);
        }
        // bio 为 null 表示不修改；空字符串（trim 后）表示清空简介。
        String bio = request.bio() == null ? user.getBio() : ProfileValidation.requireValidBio(request.bio());
        boolean nicknameChanged = !normalized.equals(currentNormalized(user));
        boolean bioChanged = !Objects.equals(bio, user.getBio());
        if (!nicknameChanged && !bioChanged) {
            return toVO(user);
        }

        int currentVersion = versionOf(user);
        if (request.version() == null || request.version() != currentVersion) {
            throw new BusinessException(ErrorCode.PROFILE_VERSION_CONFLICT, VERSION_CONFLICT_MESSAGE);
        }
        if (nicknameChanged) {
            requireNicknameAvailable(normalized, userId);
        }
        try {
            int updated = userMapper.updateProfile(userId, nickname, normalized, bio, currentVersion);
            if (updated == 0) {
                throw new BusinessException(ErrorCode.PROFILE_VERSION_CONFLICT, VERSION_CONFLICT_MESSAGE);
            }
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(ErrorCode.NICKNAME_TAKEN, NICKNAME_TAKEN_MESSAGE);
        }
        return toVO(requireUser(userId));
    }

    @Override
    public NicknameAvailabilityVO checkNicknameAvailability(long userId, String nickname) {
        if (nickname == null || nickname.isBlank()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "nickname: 昵称不能为空");
        }
        String trimmed = nickname.trim();
        if (ProfileValidation.codePointLength(trimmed) > ProfileValidation.MAX_CODE_POINTS) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "nickname: 昵称长度不能超过 16 个字符");
        }
        if (!ProfileValidation.isValidFormat(trimmed)) {
            return new NicknameAvailabilityVO(false, INVALID_FORMAT);
        }
        String normalized;
        try {
            normalized = ProfileValidation.requireValidNormalized(trimmed);
        } catch (BusinessException exception) {
            return new NicknameAvailabilityVO(false, INVALID_FORMAT);
        }
        if (sensitiveWordChecker.contains(normalized)) {
            return new NicknameAvailabilityVO(false, SENSITIVE);
        }
        Long taken = userMapper.selectCount(Wrappers.<User>lambdaQuery()
                .eq(User::getNicknameNormalized, normalized)
                .ne(User::getId, userId));
        if (taken != null && taken > 0) {
            return new NicknameAvailabilityVO(false, TAKEN);
        }
        return new NicknameAvailabilityVO(true, null);
    }

    @Override
    @Transactional
    public AvatarUploadVO uploadAvatar(long userId, MultipartFile file, Integer version) {
        if (version == null || version < 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "version: 版本不能为空");
        }
        User user = requireUser(userId);
        int currentVersion = versionOf(user);
        if (version != currentVersion) {
            throw new BusinessException(ErrorCode.PROFILE_VERSION_CONFLICT, VERSION_CONFLICT_MESSAGE);
        }
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, EMPTY_FILE_MESSAGE);
        }
        if (file.getSize() > maxAvatarSizeBytes) {
            throw new BusinessException(ErrorCode.AVATAR_TOO_LARGE);
        }
        ImageTypeDetector.ImageType imageType = detectImageType(file);
        if (imageType == null) {
            throw new BusinessException(ErrorCode.AVATAR_TYPE_UNSUPPORTED);
        }

        byte[] raw;
        try {
            raw = file.getBytes();
        } catch (IOException exception) {
            log.error("头像文件读取失败", exception);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "头像上传失败，请稍后重试");
        }
        // 真实解码校验 + 尺寸限制 + 重编码去元数据，不以扩展名或 Content-Type 判定安全
        ImageSanitizer.SanitizedImage sanitized = ImageSanitizer.sanitize(raw, imageType);

        StoredObject stored = storeObject(userId, sanitized);
        String avatarUrl = avatarUrlResolver.resolve(stored.objectKey());

        UserAvatarHistory history = new UserAvatarHistory();
        history.setUserId(userId);
        history.setObjectKey(stored.objectKey());
        history.setAvatarUrl(avatarUrl);
        history.setImageFormat(imageType.extension());
        history.setFileSize((long) sanitized.bytes().length);
        history.setWidth(sanitized.width());
        history.setHeight(sanitized.height());
        history.setReviewStatus(AvatarReviewStatus.PENDING.name());
        history.setIsCurrent(0);
        avatarHistoryMapper.insert(history);

        AvatarReviewService.ReviewOutcome outcome = avatarReviewService.review(
                imageType.extension(), sanitized.bytes().length, sanitized.bytes());
        history.setReviewStatus(outcome.status().name());
        history.setReviewNote(outcome.note());
        avatarHistoryMapper.updateById(history);

        int resultVersion = currentVersion;
        if (outcome.status() == AvatarReviewStatus.APPROVED) {
            int updated;
            try {
                updated = userMapper.updateAvatar(userId, avatarUrl, currentVersion);
            } catch (RuntimeException exception) {
                cleanupAfterFailure(history);
                throw exception;
            }
            if (updated == 0) {
                cleanupAfterFailure(history);
                throw new BusinessException(ErrorCode.PROFILE_VERSION_CONFLICT, VERSION_CONFLICT_MESSAGE);
            }
            avatarHistoryMapper.clearCurrent(userId);
            avatarHistoryMapper.markCurrent(history.getId(), userId);
            resultVersion = currentVersion + 1;
        }

        avatarHistoryService.enforceLimit(userId);

        User latest = userMapper.selectById(userId);
        LocalDateTime latestUpdatedAt = latest == null ? LocalDateTime.now() : latest.getUpdatedAt();
        int latestVersion = latest == null ? resultVersion : versionOf(latest);
        String currentAvatarUrl = latest == null ? user.getAvatarUrl() : latest.getAvatarUrl();
        String pendingUrl = outcome.status() == AvatarReviewStatus.APPROVED ? null : avatarUrl;
        return new AvatarUploadVO(currentAvatarUrl, pendingUrl, outcome.status().name(),
                String.valueOf(history.getId()), latestVersion, latestUpdatedAt);
    }

    private StoredObject storeObject(long userId, ImageSanitizer.SanitizedImage image) {
        Path temporaryFile = null;
        try {
            temporaryFile = Files.createTempFile("avatar-", "." + image.extension());
            Files.write(temporaryFile, image.bytes());
            // 不可变对象 Key：UUID，避免不同头像共用 URL 导致 CDN 缓存串图
            String objectKey = "avatars/" + userId + "/" + UUID.randomUUID() + "." + image.extension();
            return storageService.upload(temporaryFile, objectKey, image.contentType(), false);
        } catch (IOException exception) {
            log.error("头像临时文件处理失败：userId={}", userId, exception);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "头像上传失败，请稍后重试");
        } finally {
            if (temporaryFile != null) {
                try {
                    Files.deleteIfExists(temporaryFile);
                } catch (IOException exception) {
                    log.warn("头像临时文件删除失败：path={}", temporaryFile, exception);
                }
            }
        }
    }

    private void cleanupAfterFailure(UserAvatarHistory history) {
        try {
            avatarHistoryMapper.deleteById(history.getId());
        } catch (RuntimeException exception) {
            log.warn("头像历史回滚失败：id={}", history.getId());
        }
        try {
            storageService.delete(history.getObjectKey());
        } catch (RuntimeException exception) {
            log.warn("新头像对象清理失败：objectKey={}", history.getObjectKey());
        }
    }

    private ImageTypeDetector.ImageType detectImageType(MultipartFile file) {
        try (InputStream input = file.getInputStream()) {
            return ImageTypeDetector.detect(input.readNBytes(12));
        } catch (IOException exception) {
            log.error("头像文件读取失败", exception);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "头像上传失败，请稍后重试");
        }
    }

    private void requireNicknameAvailable(String normalized, long userId) {
        Long taken = userMapper.selectCount(Wrappers.<User>lambdaQuery()
                .eq(User::getNicknameNormalized, normalized)
                .ne(User::getId, userId));
        if (taken != null && taken > 0) {
            throw new BusinessException(ErrorCode.NICKNAME_TAKEN, NICKNAME_TAKEN_MESSAGE);
        }
    }

    private User requireUser(long userId) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, UNAUTHORIZED_MESSAGE);
        }
        return user;
    }

    private String currentNormalized(User user) {
        if (user.getNicknameNormalized() != null) {
            return user.getNicknameNormalized();
        }
        return ProfileValidation.normalize(user.getNickname());
    }

    private int versionOf(User user) {
        return user.getVersion() == null ? 0 : user.getVersion();
    }

    private UserProfileVO toVO(User user) {
        return new UserProfileVO(
                String.valueOf(user.getId()),
                user.getUsername(),
                user.getNickname(),
                user.getAvatarUrl(),
                user.getBio(),
                user.getCreatedAt(),
                user.getUpdatedAt(),
                versionOf(user),
                EDITABLE_FIELDS);
    }
}
