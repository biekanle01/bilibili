package com.example.backend.service.impl;

import com.example.backend.common.AdminVideoOperationType;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.VideoVisibilityStatus;
import com.example.backend.dto.AdminVideoDetailRow;
import com.example.backend.dto.AdminVideoOperationRow;
import com.example.backend.dto.AdminVideoQuery;
import com.example.backend.dto.AdminVideoRow;
import com.example.backend.dto.RestoreVideoRequest;
import com.example.backend.dto.TakedownVideoRequest;
import com.example.backend.entity.Video;
import com.example.backend.entity.VideoAdminOperation;
import com.example.backend.mapper.AdminVideoMapper;
import com.example.backend.mapper.VideoAdminOperationMapper;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.service.AdminVideoService;
import com.example.backend.service.VideoQualityService;
import com.example.backend.vo.AdminVideoDetailVO;
import com.example.backend.vo.AdminVideoListVO;
import com.example.backend.vo.AdminVideoOperationVO;
import com.example.backend.vo.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 管理员视频管理实现：状态与用户删除、处理失败保持独立，操作一律写入独立记录表。
 */
@Service
@RequiredArgsConstructor
public class AdminVideoServiceImpl implements AdminVideoService {

    private static final String VIDEO_NOT_FOUND = "视频不存在或已删除";
    private static final String ALREADY_HIDDEN = "视频已处于下架状态";
    private static final String NOT_HIDDEN = "视频当前未被管理员下架";
    private static final String INVALID_REASON = "reason: 下架原因不能为空";
    private static final int MAX_REASON_LENGTH = 500;
    private static final int MAX_PAGE_SIZE = 50;

    private final AdminVideoMapper adminVideoMapper;
    private final VideoMapper videoMapper;
    private final VideoAdminOperationMapper operationMapper;
    private final VideoQualityService videoQualityService;

    @Override
    public PageResult<AdminVideoListVO> pageVideos(AdminVideoQuery query) {
        String title = normalize(query.normalizedTitle());
        String escapedTitle = title == null ? null : escapeLike(title);
        String reviewStatus = normalize(query.getReviewStatus());
        String visibilityStatus = normalize(query.getVisibilityStatus());
        boolean oldestFirst = query.oldestFirst();

        long total = adminVideoMapper.countVideos(
                query.getVideoId(), escapedTitle, query.getUserId(), reviewStatus, visibilityStatus);
        int page = Math.max(query.getPage(), 1);
        int size = Math.min(Math.max(query.getSize(), 1), MAX_PAGE_SIZE);
        if (total == 0) {
            return new PageResult<>(List.of(), page, size, 0, false);
        }
        long offset = (long) (page - 1) * size;
        List<AdminVideoListVO> list = adminVideoMapper
                .selectVideoPage(query.getVideoId(), escapedTitle, query.getUserId(),
                        reviewStatus, visibilityStatus, oldestFirst, offset, size)
                .stream()
                .map(this::toListVO)
                .toList();
        boolean hasMore = (long) page * size < total;
        return new PageResult<>(list, page, size, total, hasMore);
    }

    @Override
    public AdminVideoDetailVO getVideoDetail(long videoId) {
        return toDetailVO(requireDetail(videoId));
    }

    @Override
    @Transactional
    public AdminVideoDetailVO takedownVideo(long videoId, long adminUserId, TakedownVideoRequest request) {
        Video video = requireVideo(videoId);
        String reason = requireReason(request == null ? null : request.reason());
        if (VideoVisibilityStatus.HIDDEN.name().equals(video.getVisibilityStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, ALREADY_HIDDEN);
        }
        // 带 visibility_status = 'VISIBLE' 条件的原子更新：并发下架时只有一个事务成功
        if (adminVideoMapper.hideVideo(videoId) == 0) {
            throw new BusinessException(ErrorCode.CONFLICT, ALREADY_HIDDEN);
        }
        saveOperation(videoId, adminUserId, AdminVideoOperationType.TAKEDOWN, reason);
        return getVideoDetail(videoId);
    }

    @Override
    @Transactional
    public AdminVideoDetailVO restoreVideo(long videoId, long adminUserId, RestoreVideoRequest request) {
        Video video = requireVideo(videoId);
        if (!VideoVisibilityStatus.HIDDEN.name().equals(video.getVisibilityStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, NOT_HIDDEN);
        }
        String reason = normalizeReason(request == null ? null : request.reason());
        // 只恢复可见状态，处理失败或审核未通过的视频仍按原状态限制播放
        if (adminVideoMapper.restoreVideo(videoId) == 0) {
            throw new BusinessException(ErrorCode.CONFLICT, NOT_HIDDEN);
        }
        saveOperation(videoId, adminUserId, AdminVideoOperationType.RESTORE, reason);
        return getVideoDetail(videoId);
    }

    @Override
    public PageResult<AdminVideoOperationVO> pageOperations(long videoId, int page, int size) {
        requireVideo(videoId);
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        long total = operationMapper.countByVideo(videoId);
        if (total == 0) {
            return new PageResult<>(List.of(), safePage, safeSize, 0, false);
        }
        long offset = (long) (safePage - 1) * safeSize;
        List<AdminVideoOperationVO> list = operationMapper
                .selectPageByVideo(videoId, offset, safeSize)
                .stream()
                .map(this::toOperationVO)
                .toList();
        boolean hasMore = (long) safePage * safeSize < total;
        return new PageResult<>(list, safePage, safeSize, total, hasMore);
    }

    private Video requireVideo(long videoId) {
        Video video = videoMapper.selectById(videoId);
        if (video == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }
        return video;
    }

    private AdminVideoDetailRow requireDetail(long videoId) {
        AdminVideoDetailRow row = adminVideoMapper.selectVideoDetail(videoId);
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }
        return row;
    }

    private void saveOperation(long videoId, long adminUserId,
                               AdminVideoOperationType type, String reason) {
        VideoAdminOperation operation = new VideoAdminOperation();
        operation.setVideoId(videoId);
        operation.setAdminUserId(adminUserId);
        operation.setOperationType(type.name());
        operation.setReason(reason);
        operation.setCreatedAt(LocalDateTime.now());
        operationMapper.insert(operation);
    }

    private String requireReason(String rawReason) {
        String reason = normalize(rawReason);
        if (reason == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, INVALID_REASON);
        }
        return normalizeReason(reason);
    }

    private String normalizeReason(String rawReason) {
        String reason = normalize(rawReason);
        if (reason != null && reason.length() > MAX_REASON_LENGTH) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "reason: 操作原因不能超过 500 个字符");
        }
        return reason;
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /**
     * 转义 LIKE 通配符，使用 '/' 作为转义符。
     */
    private String escapeLike(String value) {
        return value.replace("/", "//")
                .replace("%", "/%")
                .replace("_", "/_");
    }

    private AdminVideoListVO toListVO(AdminVideoRow row) {
        return new AdminVideoListVO(
                Objects.toString(row.getId(), null),
                row.getCoverUrl(),
                row.getTitle(),
                Objects.toString(row.getUserId(), null),
                row.getUploaderNickname(),
                row.getCreatedAt(),
                row.getReviewStatus(),
                row.getProcessingStatus(),
                row.getVisibilityStatus());
    }

    private AdminVideoDetailVO toDetailVO(AdminVideoDetailRow row) {
        return new AdminVideoDetailVO(
                Objects.toString(row.getId(), null),
                row.getTitle(),
                row.getDescription(),
                row.getCoverUrl(),
                row.getVideoUrl(),
                row.getDurationSec(),
                Objects.toString(row.getUserId(), null),
                row.getUploaderNickname(),
                row.getUploaderUsername(),
                row.getUploaderAvatarUrl(),
                row.getCreatedAt(),
                Objects.toString(row.getCategoryId(), null),
                row.getCategoryName(),
                row.getReviewStatus(),
                row.getProcessingStatus(),
                row.getProcessingError(),
                row.getVisibilityStatus(),
                row.getPlayCount() == null ? 0 : row.getPlayCount(),
                row.getLikeCount() == null ? 0 : row.getLikeCount(),
                row.getFavoriteCount() == null ? 0 : row.getFavoriteCount(),
                videoQualityService.listAvailable(row.getId()));
    }

    private AdminVideoOperationVO toOperationVO(AdminVideoOperationRow row) {
        return new AdminVideoOperationVO(
                Objects.toString(row.getId(), null),
                Objects.toString(row.getVideoId(), null),
                Objects.toString(row.getAdminUserId(), null),
                row.getAdminNickname(),
                row.getOperationType(),
                row.getReason(),
                row.getCreatedAt());
    }
}
