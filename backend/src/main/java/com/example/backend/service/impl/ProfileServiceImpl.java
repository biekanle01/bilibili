package com.example.backend.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.ImageTypeDetector;
import com.example.backend.common.ProfileValidation;
import com.example.backend.common.SensitiveWordChecker;
import com.example.backend.config.MinioProperties;
import com.example.backend.dto.UpdateProfileRequest;
import com.example.backend.entity.User;
import com.example.backend.mapper.UserMapper;
import com.example.backend.service.ProfileService;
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
 * 个人资料实现：昵称规范化与唯一性、乐观锁版本控制、头像对象存储。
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
    private final MinioProperties minioProperties;
    private final long maxAvatarSizeBytes;

    public ProfileServiceImpl(UserMapper userMapper,
                              SensitiveWordChecker sensitiveWordChecker,
                              StorageService storageService,
                              MinioProperties minioProperties,
                              @Value("${app.profile.avatar.max-size-bytes:5242880}") long maxAvatarSizeBytes) {
        this.userMapper = userMapper;
        this.sensitiveWordChecker = sensitiveWordChecker;
        this.storageService = storageService;
        this.minioProperties = minioProperties;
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
        String normalized = ProfileValidation.normalize(nickname);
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
        String normalized = ProfileValidation.normalize(trimmed);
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

        StoredObject stored = storeTemporary(userId, file, imageType);
        int updated;
        try {
            updated = userMapper.updateAvatar(userId, stored.publicUrl(), currentVersion);
        } catch (RuntimeException exception) {
            deleteQuietly(stored.objectKey());
            throw exception;
        }
        if (updated == 0) {
            deleteQuietly(stored.objectKey());
            throw new BusinessException(ErrorCode.PROFILE_VERSION_CONFLICT, VERSION_CONFLICT_MESSAGE);
        }

        deleteOldAvatar(user.getAvatarUrl(), stored.objectKey());
        User latest = userMapper.selectById(userId);
        LocalDateTime updatedAt = latest == null ? LocalDateTime.now() : latest.getUpdatedAt();
        return new AvatarUploadVO(stored.publicUrl(), currentVersion + 1, updatedAt);
    }

    private StoredObject storeTemporary(long userId, MultipartFile file, ImageTypeDetector.ImageType imageType) {
        Path temporaryFile = null;
        try {
            temporaryFile = Files.createTempFile("avatar-", "." + imageType.extension());
            try (InputStream input = file.getInputStream()) {
                Files.copy(input, temporaryFile, StandardCopyOption.REPLACE_EXISTING);
            }
            String objectKey = "avatars/" + userId + "/" + UUID.randomUUID() + "." + imageType.extension();
            return storageService.upload(temporaryFile, objectKey, imageType.contentType(), false);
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

    private ImageTypeDetector.ImageType detectImageType(MultipartFile file) {
        try (InputStream input = file.getInputStream()) {
            return ImageTypeDetector.detect(input.readNBytes(12));
        } catch (IOException exception) {
            log.error("头像文件读取失败", exception);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "头像上传失败，请稍后重试");
        }
    }

    private void deleteOldAvatar(String avatarUrl, String newObjectKey) {
        String oldObjectKey = objectKeyOf(avatarUrl);
        if (oldObjectKey == null || oldObjectKey.equals(newObjectKey)) {
            return;
        }
        try {
            storageService.delete(oldObjectKey);
        } catch (RuntimeException exception) {
            log.warn("旧头像删除失败：objectKey={}, reason={}", oldObjectKey, exception.toString());
        }
    }

    private void deleteQuietly(String objectKey) {
        try {
            storageService.delete(objectKey);
        } catch (RuntimeException exception) {
            log.warn("新头像对象清理失败：objectKey={}, reason={}", objectKey, exception.toString());
        }
    }

    private String objectKeyOf(String publicUrl) {
        if (publicUrl == null || publicUrl.isBlank()) {
            return null;
        }
        String marker = "/" + minioProperties.getBucket() + "/";
        int index = publicUrl.indexOf(marker);
        if (index < 0) {
            return null;
        }
        String objectKey = publicUrl.substring(index + marker.length());
        int queryIndex = objectKey.indexOf('?');
        if (queryIndex >= 0) {
            objectKey = objectKey.substring(0, queryIndex);
        }
        return objectKey.isBlank() ? null : objectKey;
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
