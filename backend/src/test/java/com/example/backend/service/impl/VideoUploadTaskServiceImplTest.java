package com.example.backend.service.impl;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.UploadTaskStatus;
import com.example.backend.config.MinioProperties;
import com.example.backend.config.UploadProperties;
import com.example.backend.dto.UploadCompleteRequest;
import com.example.backend.dto.UploadInitRequest;
import com.example.backend.entity.User;
import com.example.backend.entity.Video;
import com.example.backend.entity.VideoCategory;
import com.example.backend.entity.VideoUploadTask;
import com.example.backend.mapper.UserMapper;
import com.example.backend.mapper.VideoCategoryMapper;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.mapper.VideoUploadTaskMapper;
import com.example.backend.storage.StorageService;
import com.example.backend.storage.StoredObject;
import com.example.backend.vo.UploadCompleteVO;
import com.example.backend.vo.UploadInitVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VideoUploadTaskServiceImplTest {

    private static final long USER_ID = 7L;
    private static final String UPLOAD_ID = "upload123";
    private static final String OBJECT_KEY = "videos/uploads/7/upload123.mp4";

    private VideoUploadTaskMapper taskMapper;
    private VideoMapper videoMapper;
    private VideoCategoryMapper categoryMapper;
    private UserMapper userMapper;
    private StorageService storageService;
    private UploadProperties properties;
    private VideoUploadTaskServiceImpl service;

    @BeforeEach
    void setUp() {
        taskMapper = mock(VideoUploadTaskMapper.class);
        videoMapper = mock(VideoMapper.class);
        categoryMapper = mock(VideoCategoryMapper.class);
        userMapper = mock(UserMapper.class);
        storageService = mock(StorageService.class);
        properties = new UploadProperties();
        properties.setMaxSizeBytes(100L * 1024 * 1024);
        properties.setUrlExpireSeconds(900);
        properties.setTaskExpireSeconds(3600);
        MinioProperties minioProperties = new MinioProperties();
        minioProperties.setBucket("bilibili-media");
        service = new VideoUploadTaskServiceImpl(taskMapper, videoMapper, categoryMapper,
                userMapper, storageService, properties, minioProperties);
    }

    @Test
    void initUpload_shouldCreatePendingTaskAndPresignedUrl() {
        when(storageService.presignedPutUrl(anyString(), eq("video/mp4"), eq(900)))
                .thenReturn("http://minio/presigned");

        UploadInitVO result = service.initUpload(USER_ID,
                new UploadInitRequest("my video.mp4", "video/mp4", 1024L));

        ArgumentCaptor<VideoUploadTask> captor = ArgumentCaptor.forClass(VideoUploadTask.class);
        verify(taskMapper).insert(captor.capture());
        VideoUploadTask task = captor.getValue();
        assertThat(task.getUploadId()).isNotBlank();
        assertThat(task.getUserId()).isEqualTo(USER_ID);
        assertThat(task.getObjectKey()).startsWith("videos/uploads/7/").endsWith(".mp4");
        assertThat(task.getStatus()).isEqualTo(UploadTaskStatus.PENDING.name());
        assertThat(task.getDeclaredSize()).isEqualTo(1024L);
        assertThat(task.getExpiresAt()).isAfter(LocalDateTime.now());
        assertThat(result.uploadId()).isEqualTo(task.getUploadId());
        assertThat(result.uploadUrl()).isEqualTo("http://minio/presigned");
        assertThat(result.requiredHeaders()).containsEntry("Content-Type", "video/mp4");
        assertThat(result.expiresInSeconds()).isEqualTo(900);
    }

    @Test
    void initUpload_shouldRejectNonMp4Extension() {
        BusinessException exception = catchThrowableOfType(
                () -> service.initUpload(USER_ID, new UploadInitRequest("a.avi", "video/mp4", 1024L)),
                BusinessException.class);

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(taskMapper, never()).insert(any(VideoUploadTask.class));
    }

    @Test
    void initUpload_shouldRejectUnsupportedContentType() {
        BusinessException exception = catchThrowableOfType(
                () -> service.initUpload(USER_ID, new UploadInitRequest("a.mp4", "video/avi", 1024L)),
                BusinessException.class);

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
    }

    @Test
    void initUpload_shouldRejectOversizedFile() {
        BusinessException exception = catchThrowableOfType(
                () -> service.initUpload(USER_ID,
                        new UploadInitRequest("a.mp4", "video/mp4", properties.getMaxSizeBytes() + 1)),
                BusinessException.class);

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        assertThat(exception.getMessage()).contains("100 MB");
    }

    @Test
    void completeUpload_shouldCreateVideoFromStoredObject() {
        VideoUploadTask task = pendingTask();
        when(taskMapper.selectByUploadIdForUpdate(UPLOAD_ID)).thenReturn(task);
        when(categoryMapper.selectById(3L)).thenReturn(new VideoCategory());
        when(storageService.stat(OBJECT_KEY))
                .thenReturn(new StoredObject(OBJECT_KEY, "http://minio/media/a.mp4", 1024L, "video/mp4"));
        User user = new User();
        user.setId(USER_ID);
        user.setNickname("爱丽丝");
        when(userMapper.selectById(USER_ID)).thenReturn(user);
        when(videoMapper.insert(any(Video.class))).thenAnswer(invocation -> {
            Video video = invocation.getArgument(0);
            video.setId(42L);
            return 1;
        });

        UploadCompleteVO result = service.completeUpload(USER_ID,
                new UploadCompleteRequest(UPLOAD_ID, "  我的视频  ", " 简介 ", 3L, null));

        ArgumentCaptor<Video> videoCaptor = ArgumentCaptor.forClass(Video.class);
        verify(videoMapper).insert(videoCaptor.capture());
        Video video = videoCaptor.getValue();
        assertThat(video.getUserId()).isEqualTo(USER_ID);
        assertThat(video.getTitle()).isEqualTo("我的视频");
        assertThat(video.getDescription()).isEqualTo("简介");
        assertThat(video.getCategoryId()).isEqualTo(3L);
        assertThat(video.getUpName()).isEqualTo("爱丽丝");
        assertThat(video.getVideoUrl()).isEqualTo("http://minio/media/a.mp4");
        assertThat(video.getSourceObjectKey()).isEqualTo(OBJECT_KEY);
        assertThat(video.getProcessingStatus()).isEqualTo("PENDING");
        assertThat(video.getProcessingAttempts()).isZero();
        assertThat(video.getDurationSec()).isZero();
        assertThat(task.getStatus()).isEqualTo(UploadTaskStatus.COMPLETED.name());
        assertThat(task.getVideoId()).isEqualTo(42L);
        verify(taskMapper).updateById(task);
        assertThat(result.videoId()).isEqualTo("42");
        assertThat(result.videoUrl()).isEqualTo("http://minio/media/a.mp4");
    }

    @Test
    void completeUpload_shouldRejectMissingTask() {
        when(taskMapper.selectByUploadIdForUpdate(UPLOAD_ID)).thenReturn(null);

        BusinessException exception = catchThrowableOfType(
                () -> service.completeUpload(USER_ID, completeRequest()), BusinessException.class);

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void completeUpload_shouldRejectOtherUserTask() {
        VideoUploadTask task = pendingTask();
        task.setUserId(99L);
        when(taskMapper.selectByUploadIdForUpdate(UPLOAD_ID)).thenReturn(task);

        BusinessException exception = catchThrowableOfType(
                () -> service.completeUpload(USER_ID, completeRequest()), BusinessException.class);

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
        verify(storageService, never()).stat(anyString());
    }

    @Test
    void completeUpload_shouldRejectCancelledTask() {
        VideoUploadTask task = pendingTask();
        task.setStatus(UploadTaskStatus.CANCELLED.name());
        when(taskMapper.selectByUploadIdForUpdate(UPLOAD_ID)).thenReturn(task);

        BusinessException exception = catchThrowableOfType(
                () -> service.completeUpload(USER_ID, completeRequest()), BusinessException.class);

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(videoMapper, never()).insert(any(Video.class));
    }

    @Test
    void completeUpload_shouldRejectExpiredTask() {
        VideoUploadTask task = pendingTask();
        task.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        when(taskMapper.selectByUploadIdForUpdate(UPLOAD_ID)).thenReturn(task);

        BusinessException exception = catchThrowableOfType(
                () -> service.completeUpload(USER_ID, completeRequest()), BusinessException.class);

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(videoMapper, never()).insert(any(Video.class));
        verify(taskMapper, never()).updateById(any(VideoUploadTask.class));
    }

    @Test
    void completeUpload_shouldRejectWhenObjectMissing() {
        VideoUploadTask task = pendingTask();
        when(taskMapper.selectByUploadIdForUpdate(UPLOAD_ID)).thenReturn(task);
        when(categoryMapper.selectById(3L)).thenReturn(new VideoCategory());
        when(storageService.stat(OBJECT_KEY))
                .thenThrow(new BusinessException(ErrorCode.NOT_FOUND, "对象不存在"));

        BusinessException exception = catchThrowableOfType(
                () -> service.completeUpload(USER_ID, completeRequest()), BusinessException.class);

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(videoMapper, never()).insert(any(Video.class));
    }

    @Test
    void completeUpload_shouldRejectSizeMismatch() {
        VideoUploadTask task = pendingTask();
        when(taskMapper.selectByUploadIdForUpdate(UPLOAD_ID)).thenReturn(task);
        when(categoryMapper.selectById(3L)).thenReturn(new VideoCategory());
        when(storageService.stat(OBJECT_KEY))
                .thenReturn(new StoredObject(OBJECT_KEY, "http://minio/a.mp4", 2048L, "video/mp4"));

        BusinessException exception = catchThrowableOfType(
                () -> service.completeUpload(USER_ID, completeRequest()), BusinessException.class);

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        assertThat(exception.getMessage()).contains("大小");
        verify(videoMapper, never()).insert(any(Video.class));
    }

    @Test
    void completeUpload_shouldRejectNonVideoObject() {
        VideoUploadTask task = pendingTask();
        when(taskMapper.selectByUploadIdForUpdate(UPLOAD_ID)).thenReturn(task);
        when(categoryMapper.selectById(3L)).thenReturn(new VideoCategory());
        when(storageService.stat(OBJECT_KEY))
                .thenReturn(new StoredObject(OBJECT_KEY, "http://minio/a.txt", 1024L, "text/plain"));

        BusinessException exception = catchThrowableOfType(
                () -> service.completeUpload(USER_ID, completeRequest()), BusinessException.class);

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(videoMapper, never()).insert(any(Video.class));
    }

    @Test
    void completeUpload_shouldRejectMissingCategory() {
        VideoUploadTask task = pendingTask();
        when(taskMapper.selectByUploadIdForUpdate(UPLOAD_ID)).thenReturn(task);
        when(categoryMapper.selectById(3L)).thenReturn(null);

        BusinessException exception = catchThrowableOfType(
                () -> service.completeUpload(USER_ID, completeRequest()), BusinessException.class);

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(storageService, never()).stat(anyString());
        verify(videoMapper, never()).insert(any(Video.class));
    }

    @Test
    void completeUpload_shouldReturnExistingVideoOnRepeat() {
        VideoUploadTask task = pendingTask();
        task.setStatus(UploadTaskStatus.COMPLETED.name());
        task.setVideoId(42L);
        when(taskMapper.selectByUploadIdForUpdate(UPLOAD_ID)).thenReturn(task);
        Video existing = new Video();
        existing.setId(42L);
        existing.setVideoUrl("http://minio/media/existing.mp4");
        when(videoMapper.selectById(42L)).thenReturn(existing);

        UploadCompleteVO result = service.completeUpload(USER_ID, completeRequest());

        assertThat(result.videoId()).isEqualTo("42");
        assertThat(result.videoUrl()).isEqualTo("http://minio/media/existing.mp4");
        verify(videoMapper, never()).insert(any(Video.class));
    }

    @Test
    void completeUpload_shouldNotMarkTaskWhenVideoInsertFails() {
        VideoUploadTask task = pendingTask();
        when(taskMapper.selectByUploadIdForUpdate(UPLOAD_ID)).thenReturn(task);
        when(categoryMapper.selectById(3L)).thenReturn(new VideoCategory());
        when(storageService.stat(OBJECT_KEY))
                .thenReturn(new StoredObject(OBJECT_KEY, "http://minio/a.mp4", 1024L, "video/mp4"));
        User user = new User();
        user.setId(USER_ID);
        user.setNickname("爱丽丝");
        when(userMapper.selectById(USER_ID)).thenReturn(user);
        when(videoMapper.insert(any(Video.class))).thenThrow(new RuntimeException("db down"));

        RuntimeException exception = catchThrowableOfType(
                () -> service.completeUpload(USER_ID, completeRequest()), RuntimeException.class);

        assertThat(exception).isNotNull();
        assertThat(task.getStatus()).isEqualTo(UploadTaskStatus.PENDING.name());
        verify(taskMapper, never()).updateById(any(VideoUploadTask.class));
    }

    @Test
    void cancelUpload_shouldCancelPendingAndDeleteObject() {
        VideoUploadTask task = pendingTask();
        when(taskMapper.selectByUploadIdForUpdate(UPLOAD_ID)).thenReturn(task);

        service.cancelUpload(USER_ID, UPLOAD_ID);

        assertThat(task.getStatus()).isEqualTo(UploadTaskStatus.CANCELLED.name());
        verify(taskMapper).updateById(task);
        verify(storageService).delete(OBJECT_KEY);
    }

    @Test
    void cancelUpload_shouldRejectOtherUser() {
        VideoUploadTask task = pendingTask();
        task.setUserId(99L);
        when(taskMapper.selectByUploadIdForUpdate(UPLOAD_ID)).thenReturn(task);

        BusinessException exception = catchThrowableOfType(
                () -> service.cancelUpload(USER_ID, UPLOAD_ID), BusinessException.class);

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
        verify(storageService, never()).delete(anyString());
    }

    @Test
    void cancelUpload_shouldRejectCompletedTask() {
        VideoUploadTask task = pendingTask();
        task.setStatus(UploadTaskStatus.COMPLETED.name());
        task.setVideoId(42L);
        when(taskMapper.selectByUploadIdForUpdate(UPLOAD_ID)).thenReturn(task);

        BusinessException exception = catchThrowableOfType(
                () -> service.cancelUpload(USER_ID, UPLOAD_ID), BusinessException.class);

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.CONFLICT);
        verify(storageService, never()).delete(anyString());
        verify(videoMapper, never()).deleteById(any(Long.class));
    }

    @Test
    void cancelUpload_shouldBeIdempotentWhenAlreadyCancelled() {
        VideoUploadTask task = pendingTask();
        task.setStatus(UploadTaskStatus.CANCELLED.name());
        when(taskMapper.selectByUploadIdForUpdate(UPLOAD_ID)).thenReturn(task);

        service.cancelUpload(USER_ID, UPLOAD_ID);

        verify(taskMapper, never()).updateById(any(VideoUploadTask.class));
        verify(storageService, never()).delete(anyString());
    }

    @Test
    void cleanupExpiredTasks_shouldDeleteObjectThenMarkExpired() {
        VideoUploadTask task = pendingTask();
        when(taskMapper.selectExpiredPending(any(), eq(100))).thenReturn(List.of(task));
        when(taskMapper.markExpired(UPLOAD_ID)).thenReturn(1);

        int cleaned = service.cleanupExpiredTasks();

        assertThat(cleaned).isEqualTo(1);
        verify(storageService).delete(OBJECT_KEY);
        verify(taskMapper).markExpired(UPLOAD_ID);
    }

    @Test
    void cleanupExpiredTasks_shouldKeepTaskWhenDeleteFails() {
        VideoUploadTask task = pendingTask();
        when(taskMapper.selectExpiredPending(any(), eq(100))).thenReturn(List.of(task));
        doThrow(new RuntimeException("minio down")).when(storageService).delete(OBJECT_KEY);

        int cleaned = service.cleanupExpiredTasks();

        assertThat(cleaned).isZero();
        verify(taskMapper, never()).markExpired(anyString());
    }

    @Test
    void cleanupExpiredTasks_shouldHandleEmptyBatch() {
        when(taskMapper.selectExpiredPending(any(), eq(100))).thenReturn(List.of());

        assertThat(service.cleanupExpiredTasks()).isZero();
        verify(storageService, never()).delete(anyString());
    }

    private VideoUploadTask pendingTask() {
        VideoUploadTask task = new VideoUploadTask();
        task.setUploadId(UPLOAD_ID);
        task.setUserId(USER_ID);
        task.setObjectKey(OBJECT_KEY);
        task.setOriginalFilename("a.mp4");
        task.setContentType("video/mp4");
        task.setDeclaredSize(1024L);
        task.setStatus(UploadTaskStatus.PENDING.name());
        task.setExpiresAt(LocalDateTime.now().plusMinutes(30));
        return task;
    }

    private UploadCompleteRequest completeRequest() {
        return new UploadCompleteRequest(UPLOAD_ID, "我的视频", "简介", 3L, null);
    }
}
