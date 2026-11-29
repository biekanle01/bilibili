package com.example.backend.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.ProfileValidation;
import com.example.backend.common.SensitiveWordChecker;
import com.example.backend.common.VideoProcessingStatus;
import com.example.backend.config.MinioProperties;
import com.example.backend.dto.UpdateVideoRequest;
import com.example.backend.dto.VideoManagementPageQuery;
import com.example.backend.dto.VideoManagementRow;
import com.example.backend.entity.Video;
import com.example.backend.mapper.VideoCategoryMapper;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.service.VideoManagementService;
import com.example.backend.service.VideoQualityService;
import com.example.backend.storage.StorageService;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.VideoManagementVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 投稿管理实现：所有权校验、可编辑字段更新与安全删除。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VideoManagementServiceImpl implements VideoManagementService {

    private static final String VIDEO_NOT_FOUND = "视频不存在或已删除";
    private static final String NO_PERMISSION = "无权操作该视频";
    private static final String PROCESSING_NOT_EDITABLE = "视频处理中，暂不能编辑";
    private static final String INVALID_TITLE = "title: 视频标题需为 1–120 个字符";
    private static final String INVALID_DESCRIPTION = "description: 视频简介不能超过 2000 个字符";
    private static final String CATEGORY_NOT_FOUND = "categoryId: 视频分类不存在或已删除";
    private static final String SENSITIVE_CONTENT = "视频标题或简介包含敏感词";
    private static final int MAX_TITLE_CODE_POINTS = 120;
    private static final int MAX_DESCRIPTION_CODE_POINTS = 2000;

    private final VideoMapper videoMapper;
    private final VideoCategoryMapper categoryMapper;
    private final SensitiveWordChecker sensitiveWordChecker;
    private final StorageService storageService;
    private final MinioProperties minioProperties;
    private final VideoQualityService videoQualityService;

    @Override
    public PageResult<VideoManagementVO> pageMyVideos(long userId, VideoManagementPageQuery query) {
        String keyword = query.normalizedKeyword();
        String escapedKeyword = keyword == null ? null : escapeLike(keyword);
        Page<VideoManagementRow> result = videoMapper.selectManagedVideos(
                new Page<>(query.getPage(), query.getSize()),
                userId,
                query.normalizedStatus(),
                escapedKeyword);
        List<VideoManagementVO> list = result.getRecords().stream()
                .map(this::toVO)
                .toList();
        boolean hasMore = (long) query.getPage() * query.getSize() < result.getTotal();
        return new PageResult<>(list, result.getCurrent(), result.getSize(), result.getTotal(), hasMore);
    }

    @Override
    public VideoManagementVO updateVideo(long userId, long videoId, UpdateVideoRequest request) {
        Video video = requireOwnedVideo(userId, videoId);
        if (VideoProcessingStatus.PROCESSING.name().equals(video.getProcessingStatus())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, PROCESSING_NOT_EDITABLE);
        }

        String title = request.title() == null ? "" : request.title().trim();
        if (title.isEmpty() || ProfileValidation.codePointLength(title) > MAX_TITLE_CODE_POINTS) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, INVALID_TITLE);
        }
        String description = request.description() == null ? "" : request.description().trim();
        if (ProfileValidation.codePointLength(description) > MAX_DESCRIPTION_CODE_POINTS) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, INVALID_DESCRIPTION);
        }
        if (request.categoryId() == null || categoryMapper.selectById(request.categoryId()) == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, CATEGORY_NOT_FOUND);
        }
        if (sensitiveWordChecker.contains(title) || sensitiveWordChecker.contains(description)) {
            throw new BusinessException(ErrorCode.CONTENT_SENSITIVE, SENSITIVE_CONTENT);
        }

        int affected = videoMapper.updateManagedVideo(
                videoId, userId, title, description, request.categoryId());
        if (affected == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }
        VideoManagementRow row = videoMapper.selectManagedVideo(videoId, userId);
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }
        return toVO(row);
    }

    @Override
    public void deleteVideo(long userId, long videoId) {
        Video video = requireOwnedVideo(userId, videoId);

        // 先提交逻辑删除；删除后公开查询、处理任务领取与处理结果更新都会跳过该视频。
        int affected = videoMapper.softDeleteManagedVideo(videoId, userId);
        if (affected == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }

        // 数据库删除成功后再尽力清理媒体文件；失败只记录日志，数据库记录仍保留对象 Key 供后续排查。
        cleanupOwnedMedia(video, userId);
    }

    private Video requireOwnedVideo(long userId, long videoId) {
        Video video = videoMapper.selectById(videoId);
        if (video == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }
        if (video.getUserId() == null || !Objects.equals(video.getUserId(), userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, NO_PERMISSION);
        }
        return video;
    }

    /**
     * 只删除能确认属于当前视频的对象，避免误删共享文件或其他用户资源。
     */
    private void cleanupOwnedMedia(Video video, long userId) {
        Set<String> objectKeys = new LinkedHashSet<>();
        String sourceKey = video.getSourceObjectKey();
        if (sourceKey != null && sourceKey.startsWith("videos/uploads/" + userId + "/")) {
            objectKeys.add(sourceKey);
        }

        String processedKey = objectKeyOf(video.getVideoUrl());
        if (processedKey != null && processedKey.startsWith("videos/processed/" + video.getId() + "/")) {
            objectKeys.add(processedKey);
        }

        String coverKey = objectKeyOf(video.getCoverUrl());
        if (coverKey != null && coverKey.startsWith("covers/generated/" + video.getId() + "/")) {
            objectKeys.add(coverKey);
        }

        String customCoverKey = objectKeyOf(video.getCoverUrl());
        if (customCoverKey != null
                && customCoverKey.startsWith("covers/custom/" + userId + "/")
                && !isCoverReferencedElsewhere(video)) {
            objectKeys.add(customCoverKey);
        }

        for (String objectKey : objectKeys) {
            try {
                storageService.delete(objectKey);
            } catch (RuntimeException exception) {
                log.warn("删除投稿媒体对象失败：videoId={}, objectKey={}", video.getId(), objectKey, exception);
            }
        }

        // 清理该视频的全部清晰度文件与记录，仅匹配本视频对象前缀。
        try {
            videoQualityService.deleteForVideo(video.getId());
        } catch (RuntimeException exception) {
            log.warn("删除投稿清晰度文件失败：videoId={}", video.getId(), exception);
        }
    }

    /**
     * 自定义封面可能被多个视频复用，删除前确认没有其他视频仍在引用。
     */
    private boolean isCoverReferencedElsewhere(Video video) {
        if (!StringUtils.hasText(video.getCoverUrl())) {
            return false;
        }
        Long count = videoMapper.selectCount(Wrappers.<Video>lambdaQuery()
                .eq(Video::getCoverUrl, video.getCoverUrl())
                .ne(Video::getId, video.getId()));
        return count != null && count > 0;
    }

    private String objectKeyOf(String publicUrl) {
        if (!StringUtils.hasText(publicUrl)) {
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

    private String escapeLike(String value) {
        return value.replace("/", "//")
                .replace("%", "/%")
                .replace("_", "/_");
    }

    private VideoManagementVO toVO(VideoManagementRow row) {
        return new VideoManagementVO(
                String.valueOf(row.getId()),
                row.getTitle(),
                row.getDescription(),
                row.getCoverUrl(),
                row.getDurationSec(),
                row.getPlayCount(),
                row.getLikeCount() == null ? 0L : row.getLikeCount(),
                row.getCategoryId() == null ? null : String.valueOf(row.getCategoryId()),
                row.getProcessingStatus(),
                row.getProcessingError(),
                row.getCreatedAt());
    }
}
