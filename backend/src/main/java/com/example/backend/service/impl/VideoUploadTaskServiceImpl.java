package com.example.backend.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.UploadTaskStatus;
import com.example.backend.common.VideoProcessingStatus;
import com.example.backend.config.MinioProperties;
import com.example.backend.config.UploadProperties;
import com.example.backend.dto.UploadCompleteRequest;
import com.example.backend.dto.UploadInitRequest;
import com.example.backend.entity.User;
import com.example.backend.entity.Video;
import com.example.backend.entity.VideoUploadTask;
import com.example.backend.mapper.UserMapper;
import com.example.backend.mapper.VideoCategoryMapper;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.mapper.VideoUploadTaskMapper;
import com.example.backend.service.VideoUploadTaskService;
import com.example.backend.storage.StorageService;
import com.example.backend.storage.StoredObject;
import com.example.backend.vo.UploadCompleteVO;
import com.example.backend.vo.UploadInitVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * <p>
 * 视频上传任务 服务实现类
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VideoUploadTaskServiceImpl extends ServiceImpl<VideoUploadTaskMapper, VideoUploadTask>
        implements VideoUploadTaskService {

    private static final String VIDEO_MP4 = "video/mp4";
    private static final int MAX_TITLE_LENGTH = 120;
    private static final int MAX_DESCRIPTION_LENGTH = 2000;
    private static final int CLEANUP_BATCH_SIZE = 100;
    private static final String OBJECT_PREFIX = "videos/uploads/";

    private final VideoUploadTaskMapper taskMapper;

    private final VideoMapper videoMapper;

    private final VideoCategoryMapper categoryMapper;

    private final UserMapper userMapper;

    private final StorageService storageService;

    private final UploadProperties uploadProperties;

    private final MinioProperties minioProperties;

    @Override
    @Transactional
    public UploadInitVO initUpload(long userId, UploadInitRequest request) {
        String filename = request.filename() == null ? "" : request.filename().trim();
        String contentType = request.contentType() == null
                ? "" : request.contentType().trim().toLowerCase(Locale.ROOT);
        long fileSize = request.fileSize() == null ? 0 : request.fileSize();

        if (!filename.toLowerCase(Locale.ROOT).endsWith(".mp4")) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "仅支持 MP4 格式的视频文件");
        }
        if (!VIDEO_MP4.equals(contentType)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "视频内容类型必须为 video/mp4");
        }
        if (fileSize <= 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "视频文件不能为空");
        }
        if (fileSize > uploadProperties.getMaxSizeBytes()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "视频文件不能超过 " + maxSizeMegabytes() + " MB");
        }

        String uploadId = UUID.randomUUID().toString().replace("-", "");
        String objectKey = OBJECT_PREFIX + userId + "/" + uploadId + ".mp4";

        VideoUploadTask task = new VideoUploadTask();
        task.setUploadId(uploadId);
        task.setUserId(userId);
        task.setObjectKey(objectKey);
        task.setOriginalFilename(filename);
        task.setContentType(VIDEO_MP4);
        task.setDeclaredSize(fileSize);
        task.setStatus(UploadTaskStatus.PENDING.name());
        task.setExpiresAt(LocalDateTime.now().plusSeconds(uploadProperties.getTaskExpireSeconds()));
        taskMapper.insert(task);

        String uploadUrl = storageService.presignedPutUrl(
                objectKey, VIDEO_MP4, uploadProperties.getUrlExpireSeconds());
        return new UploadInitVO(
                uploadId,
                uploadUrl,
                uploadProperties.getUrlExpireSeconds(),
                Map.of("Content-Type", VIDEO_MP4));
    }

    @Override
    @Transactional
    public UploadCompleteVO completeUpload(long userId, UploadCompleteRequest request) {
        VideoUploadTask task = requireTaskForUpdate(request.uploadId());
        requireOwner(task, userId);

        if (UploadTaskStatus.COMPLETED.name().equals(task.getStatus())) {
            return completedResult(task);
        }
        if (UploadTaskStatus.CANCELLED.name().equals(task.getStatus())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "上传任务已取消，无法发布");
        }
        if (UploadTaskStatus.EXPIRED.name().equals(task.getStatus())
                || task.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "上传任务已过期，请重新上传");
        }

        String title = request.title() == null ? "" : request.title().trim();
        if (title.isEmpty() || title.length() > MAX_TITLE_LENGTH) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "视频标题需为 1–120 个字符");
        }
        String description = request.description() == null ? "" : request.description().trim();
        if (description.length() > MAX_DESCRIPTION_LENGTH) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "视频简介不能超过 2000 个字符");
        }
        if (request.categoryId() == null || categoryMapper.selectById(request.categoryId()) == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "视频分类不存在或已删除");
        }

        StoredObject object = statUploadedObject(task);
        if (object.size() != task.getDeclaredSize()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "上传文件大小与声明不一致，请重新上传");
        }
        if (object.contentType() == null
                || !object.contentType().toLowerCase(Locale.ROOT).startsWith(VIDEO_MP4)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "上传对象不是有效的 MP4 视频");
        }

        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "当前用户不存在或已注销");
        }

        String customCoverUrl = resolveCustomCover(userId, request.coverUrl());

        Video video = new Video();
        video.setUserId(userId);
        video.setTitle(title);
        video.setCoverUrl(customCoverUrl != null
                ? customCoverUrl
                : "https://picsum.photos/seed/" + task.getUploadId() + "/640/360");
        video.setVideoUrl(object.publicUrl());
        video.setSourceObjectKey(task.getObjectKey());
        video.setProcessingStatus(VideoProcessingStatus.PENDING.name());
        video.setProcessingAttempts(0);
        video.setDurationSec(0);
        video.setPlayCount(0L);
        video.setUpName(StringUtils.hasText(user.getNickname()) ? user.getNickname() : user.getUsername());
        video.setCategoryId(request.categoryId());
        video.setDescription(description);
        videoMapper.insert(video);

        task.setStatus(UploadTaskStatus.COMPLETED.name());
        task.setVideoId(video.getId());
        taskMapper.updateById(task);

        return new UploadCompleteVO(String.valueOf(video.getId()), video.getVideoUrl());
    }

    @Override
    @Transactional
    public void cancelUpload(long userId, String uploadId) {
        VideoUploadTask task = requireTaskForUpdate(uploadId);
        requireOwner(task, userId);

        if (UploadTaskStatus.COMPLETED.name().equals(task.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "视频已发布，不能取消上传任务");
        }
        if (UploadTaskStatus.CANCELLED.name().equals(task.getStatus())) {
            return;
        }

        task.setStatus(UploadTaskStatus.CANCELLED.name());
        taskMapper.updateById(task);
        deleteTaskObjectSafely(task);
    }

    @Override
    @Transactional
    public int cleanupExpiredTasks() {
        var expiredTasks = taskMapper.selectExpiredPending(LocalDateTime.now(), CLEANUP_BATCH_SIZE);
        int cleaned = 0;
        for (VideoUploadTask task : expiredTasks) {
            try {
                storageService.delete(task.getObjectKey());
            } catch (RuntimeException exception) {
                log.warn("清理过期上传对象失败，保留任务待下次重试：uploadId={}", task.getUploadId(), exception);
                continue;
            }
            cleaned += taskMapper.markExpired(task.getUploadId());
        }
        return cleaned;
    }

    private VideoUploadTask requireTaskForUpdate(String uploadId) {
        VideoUploadTask task = taskMapper.selectByUploadIdForUpdate(uploadId);
        if (task == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "上传任务不存在");
        }
        return task;
    }

    private void requireOwner(VideoUploadTask task, long userId) {
        if (!Objects.equals(task.getUserId(), userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权操作该上传任务");
        }
    }

    private StoredObject statUploadedObject(VideoUploadTask task) {
        try {
            return storageService.stat(task.getObjectKey());
        } catch (BusinessException exception) {
            if (exception.getErrorCode() == ErrorCode.NOT_FOUND) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, "视频尚未上传完成，请先上传文件");
            }
            throw exception;
        }
    }

    /**
     * 只接受当前用户通过封面上传接口生成的地址，避免外部 URL 被写入封面字段。
     */
    private String resolveCustomCover(long userId, String coverUrl) {
        if (!StringUtils.hasText(coverUrl)) {
            return null;
        }
        String objectKey = objectKeyOf(coverUrl.trim());
        String prefix = "covers/custom/" + userId + "/";
        if (objectKey == null || !objectKey.startsWith(prefix)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "自定义封面无效，请重新上传");
        }
        if (!storageService.exists(objectKey)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "自定义封面不存在，请重新上传");
        }
        return storageService.publicUrl(objectKey);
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

    private UploadCompleteVO completedResult(VideoUploadTask task) {
        Video video = task.getVideoId() == null ? null : videoMapper.selectById(task.getVideoId());
        if (video != null) {
            return new UploadCompleteVO(String.valueOf(video.getId()), video.getVideoUrl());
        }
        return new UploadCompleteVO(
                task.getVideoId() == null ? null : String.valueOf(task.getVideoId()),
                storageService.publicUrl(task.getObjectKey()));
    }

    private void deleteTaskObjectSafely(VideoUploadTask task) {
        try {
            storageService.delete(task.getObjectKey());
        } catch (RuntimeException exception) {
            log.warn("取消上传后清理临时对象失败：uploadId={}", task.getUploadId(), exception);
        }
    }

    private long maxSizeMegabytes() {
        return Math.max(1, uploadProperties.getMaxSizeBytes() / (1024 * 1024));
    }
}
