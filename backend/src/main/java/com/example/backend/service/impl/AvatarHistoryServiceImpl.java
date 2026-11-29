package com.example.backend.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.backend.common.AvatarReviewStatus;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.config.AvatarProperties;
import com.example.backend.entity.User;
import com.example.backend.entity.UserAvatarHistory;
import com.example.backend.mapper.UserAvatarHistoryMapper;
import com.example.backend.mapper.UserMapper;
import com.example.backend.service.AvatarHistoryService;
import com.example.backend.storage.StorageService;
import com.example.backend.vo.AvatarHistoryVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 头像历史实现：当前头像通过 app_user.avatar_url 展示，历史记录独立维护，恢复遵循乐观锁。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AvatarHistoryServiceImpl implements AvatarHistoryService {

    private static final String VERSION_CONFLICT = "资料已在其他页面更新，请刷新后重试";
    private static final String CURRENT_NOT_DELETABLE = "当前头像不能直接删除，请先切换到其他头像";

    private final UserMapper userMapper;
    private final UserAvatarHistoryMapper historyMapper;
    private final StorageService storageService;
    private final AvatarProperties avatarProperties;

    @Override
    public List<AvatarHistoryVO> list(long userId) {
        return historyMapper.selectList(Wrappers.<UserAvatarHistory>lambdaQuery()
                        .eq(UserAvatarHistory::getUserId, userId)
                        .orderByDesc(UserAvatarHistory::getCreatedAt))
                .stream()
                .map(this::toVO)
                .toList();
    }

    @Override
    @Transactional
    public AvatarHistoryVO restore(long userId, long historyId, int version) {
        UserAvatarHistory history = requireOwned(userId, historyId);
        if (!AvatarReviewStatus.APPROVED.name().equals(history.getReviewStatus())) {
            throw new BusinessException(AvatarReviewStatus.REJECTED.name().equals(history.getReviewStatus())
                    ? ErrorCode.AVATAR_REVIEW_REJECTED
                    : ErrorCode.AVATAR_PENDING_REVIEW);
        }
        if (Integer.valueOf(1).equals(history.getIsCurrent())) {
            return toVO(history);
        }
        applyCurrent(userId, history, version);
        return toVO(requireOwned(userId, historyId));
    }

    @Override
    @Transactional
    public void delete(long userId, long historyId) {
        UserAvatarHistory history = requireOwned(userId, historyId);
        if (Integer.valueOf(1).equals(history.getIsCurrent())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, CURRENT_NOT_DELETABLE);
        }
        historyMapper.deleteById(historyId);
        deleteObjectQuietly(history.getObjectKey());
    }

    @Override
    @Transactional
    public AvatarHistoryVO review(long userId, long historyId, String status, String note) {
        UserAvatarHistory history = requireOwned(userId, historyId);
        AvatarReviewStatus reviewStatus = parseStatus(status);
        if (reviewStatus == AvatarReviewStatus.REJECTED && Integer.valueOf(1).equals(history.getIsCurrent())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "不能拒绝当前正在使用的头像");
        }
        history.setReviewStatus(reviewStatus.name());
        history.setReviewNote(note);
        history.setUpdatedAt(LocalDateTime.now());
        historyMapper.updateById(history);

        if (reviewStatus == AvatarReviewStatus.APPROVED) {
            applyCurrentWithRetry(userId, history);
        }
        return toVO(requireOwned(userId, historyId));
    }

    @Override
    @Transactional
    public void enforceLimit(long userId) {
        int max = Math.max(1, avatarProperties.getMaxHistoryRecords());
        List<UserAvatarHistory> all = historyMapper.selectList(Wrappers.<UserAvatarHistory>lambdaQuery()
                .eq(UserAvatarHistory::getUserId, userId)
                .orderByDesc(UserAvatarHistory::getCreatedAt));
        if (all.size() <= max) {
            return;
        }
        List<UserAvatarHistory> overflow = all.subList(max, all.size());
        for (UserAvatarHistory history : overflow) {
            if (Integer.valueOf(1).equals(history.getIsCurrent())) {
                continue;
            }
            historyMapper.deleteById(history.getId());
            deleteObjectQuietly(history.getObjectKey());
        }
    }

    private void applyCurrent(long userId, UserAvatarHistory history, int version) {
        int updated = userMapper.updateAvatar(userId, history.getAvatarUrl(), version);
        if (updated == 0) {
            throw new BusinessException(ErrorCode.PROFILE_VERSION_CONFLICT, VERSION_CONFLICT);
        }
        markCurrent(userId, history);
    }

    private void applyCurrentWithRetry(long userId, UserAvatarHistory history) {
        for (int attempt = 0; attempt < 2; attempt += 1) {
            User user = userMapper.selectById(userId);
            if (user == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在");
            }
            int version = user.getVersion() == null ? 0 : user.getVersion();
            int updated = userMapper.updateAvatar(userId, history.getAvatarUrl(), version);
            if (updated > 0) {
                markCurrent(userId, history);
                return;
            }
        }
        throw new BusinessException(ErrorCode.PROFILE_VERSION_CONFLICT, VERSION_CONFLICT);
    }

    private void markCurrent(long userId, UserAvatarHistory history) {
        historyMapper.clearCurrent(userId);
        historyMapper.markCurrent(history.getId(), userId);
    }

    private UserAvatarHistory requireOwned(long userId, long historyId) {
        UserAvatarHistory history = historyMapper.selectById(historyId);
        if (history == null || !history.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "头像记录不存在");
        }
        return history;
    }

    private AvatarReviewStatus parseStatus(String status) {
        try {
            return AvatarReviewStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "审核状态非法");
        }
    }

    private void deleteObjectQuietly(String objectKey) {
        if (objectKey == null || objectKey.isBlank()) {
            return;
        }
        try {
            storageService.delete(objectKey);
        } catch (RuntimeException exception) {
            log.warn("头像对象清理失败：objectKey={}, reason={}", objectKey, exception.toString());
        }
    }

    private AvatarHistoryVO toVO(UserAvatarHistory history) {
        return new AvatarHistoryVO(
                String.valueOf(history.getId()),
                history.getAvatarUrl(),
                history.getImageFormat(),
                history.getFileSize() == null ? 0L : history.getFileSize(),
                history.getWidth(),
                history.getHeight(),
                history.getReviewStatus(),
                history.getReviewNote(),
                Integer.valueOf(1).equals(history.getIsCurrent()),
                history.getCreatedAt());
    }
}
