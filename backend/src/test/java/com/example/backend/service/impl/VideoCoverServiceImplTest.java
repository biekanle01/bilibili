package com.example.backend.service.impl;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.config.MinioProperties;
import com.example.backend.config.ProcessingProperties;
import com.example.backend.dto.VideoManagementRow;
import com.example.backend.entity.Video;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.processing.FfmpegTranscoder;
import com.example.backend.storage.StorageService;
import com.example.backend.storage.StoredObject;
import com.example.backend.vo.CoverUploadVO;
import com.example.backend.vo.VideoManagementVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VideoCoverServiceImplTest {

    private static final long USER_ID = 7L;
    private static final long VIDEO_ID = 1L;
    private static final long MAX_COVER_SIZE = 5L * 1024 * 1024;

    private VideoMapper videoMapper;
    private StorageService storageService;
    private FfmpegTranscoder transcoder;
    private VideoCoverServiceImpl service;

    @BeforeEach
    void setUp() {
        videoMapper = mock(VideoMapper.class);
        storageService = mock(StorageService.class);
        transcoder = mock(FfmpegTranscoder.class);
        MinioProperties minioProperties = new MinioProperties();
        minioProperties.setBucket("bilibili-media");
        service = new VideoCoverServiceImpl(videoMapper, storageService, minioProperties,
                transcoder, new ProcessingProperties(), MAX_COVER_SIZE);
    }

    @ParameterizedTest
    @MethodSource("supportedImages")
    void uploadDraftCover_shouldStoreUnderUserNamespace(byte[] content, String contentType, String extension) {
        stubUpload();

        CoverUploadVO result = service.uploadDraftCover(USER_ID,
                multipart("cover." + extension, contentType, content));

        assertThat(result.coverUrl()).startsWith("http://localhost:9000/bilibili-media/covers/custom/7/")
                .endsWith("." + extension);
        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        verify(storageService).upload(any(Path.class), key.capture(), eq(contentType), eq(false));
        assertThat(key.getValue()).startsWith("covers/custom/7/").endsWith("." + extension);
    }

    @Test
    void uploadDraftCover_shouldRejectFakeImage() {
        BusinessException exception = exceptionOf(() -> service.uploadDraftCover(USER_ID,
                multipart("cover.png", "image/png", "not-an-image".getBytes())));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.COVER_TYPE_UNSUPPORTED);
        verify(storageService, never()).upload(any(), anyString(), anyString(), anyBoolean());
    }

    @Test
    void uploadDraftCover_shouldRejectOversizedFile() {
        byte[] oversized = new byte[(int) MAX_COVER_SIZE + 1];
        oversized[0] = (byte) 0xFF;
        oversized[1] = (byte) 0xD8;
        oversized[2] = (byte) 0xFF;

        BusinessException exception = exceptionOf(() -> service.uploadDraftCover(USER_ID,
                multipart("cover.jpg", "image/jpeg", oversized)));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.COVER_TOO_LARGE);
        verify(storageService, never()).upload(any(), anyString(), anyString(), anyBoolean());
    }

    @Test
    void uploadDraftCover_shouldRejectEmptyFile() {
        BusinessException exception = exceptionOf(() -> service.uploadDraftCover(USER_ID,
                multipart("cover.png", "image/png", new byte[0])));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
    }

    @Test
    void replaceCover_shouldUpdateAndDeleteOldCustomCover() {
        when(videoMapper.selectById(VIDEO_ID)).thenReturn(ownedVideo("COMPLETED"));
        when(videoMapper.selectCount(any())).thenReturn(0L);
        when(videoMapper.updateVideoCover(eq(VIDEO_ID), eq(USER_ID), anyString())).thenReturn(1);
        when(videoMapper.selectManagedVideo(VIDEO_ID, USER_ID)).thenReturn(row());
        stubUpload();

        VideoManagementVO result = service.replaceCover(USER_ID, VIDEO_ID,
                multipart("cover.png", "image/png", png()));

        assertThat(result.id()).isEqualTo("1");
        assertThat(result.coverUrl()).startsWith("http://localhost:9000/bilibili-media/covers/custom/7/");
        ArgumentCaptor<String> newUrl = ArgumentCaptor.forClass(String.class);
        verify(videoMapper).updateVideoCover(eq(VIDEO_ID), eq(USER_ID), newUrl.capture());
        assertThat(newUrl.getValue()).startsWith("http://localhost:9000/bilibili-media/covers/custom/7/");
        verify(storageService).delete("covers/custom/7/old.png");
        verify(videoMapper, never()).updateManagedVideo(anyLong(), anyLong(), any(), any(), anyLong());
    }

    @Test
    void replaceCover_shouldKeepOldCoverWhenStillReferenced() {
        when(videoMapper.selectById(VIDEO_ID)).thenReturn(ownedVideo("COMPLETED"));
        when(videoMapper.selectCount(any())).thenReturn(1L);
        when(videoMapper.updateVideoCover(eq(VIDEO_ID), eq(USER_ID), anyString())).thenReturn(1);
        when(videoMapper.selectManagedVideo(VIDEO_ID, USER_ID)).thenReturn(row());
        stubUpload();

        service.replaceCover(USER_ID, VIDEO_ID, multipart("cover.png", "image/png", png()));

        verify(storageService, never()).delete("covers/custom/7/old.png");
    }

    @Test
    void replaceCover_shouldRejectOtherUsersVideo() {
        Video video = ownedVideo("COMPLETED");
        video.setUserId(99L);
        when(videoMapper.selectById(VIDEO_ID)).thenReturn(video);

        BusinessException exception = exceptionOf(() -> service.replaceCover(USER_ID, VIDEO_ID,
                multipart("cover.png", "image/png", png())));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.FORBIDDEN);
        verify(storageService, never()).upload(any(), anyString(), anyString(), anyBoolean());
        verify(videoMapper, never()).updateVideoCover(anyLong(), anyLong(), anyString());
    }

    @Test
    void replaceCover_shouldRejectProcessingVideo() {
        when(videoMapper.selectById(VIDEO_ID)).thenReturn(ownedVideo("PROCESSING"));

        BusinessException exception = exceptionOf(() -> service.replaceCover(USER_ID, VIDEO_ID,
                multipart("cover.png", "image/png", png())));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
        verify(storageService, never()).upload(any(), anyString(), anyString(), anyBoolean());
    }

    @Test
    void replaceCover_shouldDeleteNewObjectAndKeepOldWhenUpdateFails() {
        when(videoMapper.selectById(VIDEO_ID)).thenReturn(ownedVideo("COMPLETED"));
        when(videoMapper.updateVideoCover(eq(VIDEO_ID), eq(USER_ID), anyString())).thenReturn(0);
        stubUpload();

        BusinessException exception = exceptionOf(() -> service.replaceCover(USER_ID, VIDEO_ID,
                multipart("cover.png", "image/png", png())));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        verify(storageService).upload(any(Path.class), key.capture(), anyString(), eq(false));
        verify(storageService).delete(key.getValue());
        verify(storageService, never()).delete("covers/custom/7/old.png");
    }

    @Test
    void replaceCover_shouldKeepOldCoverWhenCleanupFails() {
        when(videoMapper.selectById(VIDEO_ID)).thenReturn(ownedVideo("COMPLETED"));
        when(videoMapper.selectCount(any())).thenReturn(0L);
        when(videoMapper.updateVideoCover(eq(VIDEO_ID), eq(USER_ID), anyString())).thenReturn(1);
        when(videoMapper.selectManagedVideo(VIDEO_ID, USER_ID)).thenReturn(row());
        stubUpload();
        doThrow(new RuntimeException("minio down"))
                .when(storageService).delete("covers/custom/7/old.png");

        VideoManagementVO result = service.replaceCover(USER_ID, VIDEO_ID,
                multipart("cover.png", "image/png", png()));

        assertThat(result.coverUrl()).startsWith("http://localhost:9000/bilibili-media/covers/custom/7/");
    }

    @Test
    void replaceCover_shouldNotDeleteGeneratedCover() {
        Video video = ownedVideo("COMPLETED");
        video.setCoverUrl("http://localhost:9000/bilibili-media/covers/generated/1/a.jpg");
        when(videoMapper.selectById(VIDEO_ID)).thenReturn(video);
        when(videoMapper.updateVideoCover(eq(VIDEO_ID), eq(USER_ID), anyString())).thenReturn(1);
        when(videoMapper.selectManagedVideo(VIDEO_ID, USER_ID)).thenReturn(row());
        stubUpload();

        service.replaceCover(USER_ID, VIDEO_ID, multipart("cover.png", "image/png", png()));

        verify(storageService, never()).delete("covers/generated/1/a.jpg");
    }

    @Test
    void extractFrameCover_shouldRejectWhenVideoSourceMissing() {
        Video video = ownedVideo("COMPLETED");
        video.setVideoUrl(null);
        video.setSourceObjectKey(null);
        when(videoMapper.selectById(VIDEO_ID)).thenReturn(video);

        BusinessException exception = exceptionOf(() -> service.extractFrameCover(USER_ID, VIDEO_ID, 3));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
    }

    @Test
    void extractFrameCover_shouldRejectTimeOutOfRange() {
        Video video = ownedVideo("COMPLETED");
        video.setDurationSec(10);
        when(videoMapper.selectById(VIDEO_ID)).thenReturn(video);

        BusinessException exception = exceptionOf(() -> service.extractFrameCover(USER_ID, VIDEO_ID, 11));

        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
    }

    private void stubUpload() {
        when(storageService.upload(any(Path.class), anyString(), anyString(), anyBoolean()))
                .thenAnswer(invocation -> {
                    String objectKey = invocation.getArgument(1);
                    return new StoredObject(objectKey,
                            "http://localhost:9000/bilibili-media/" + objectKey, 100,
                            invocation.getArgument(2));
                });
    }

    private Video ownedVideo(String status) {
        Video video = new Video();
        video.setId(VIDEO_ID);
        video.setUserId(USER_ID);
        video.setCoverUrl("http://localhost:9000/bilibili-media/covers/custom/7/old.png");
        video.setVideoUrl("http://localhost:9000/bilibili-media/videos/processed/1/a.mp4");
        video.setSourceObjectKey("videos/uploads/7/u1.mp4");
        video.setProcessingStatus(status);
        return video;
    }

    private VideoManagementRow row() {
        VideoManagementRow row = new VideoManagementRow();
        row.setId(VIDEO_ID);
        row.setTitle("测试视频");
        row.setDescription("简介");
        row.setCoverUrl("http://localhost:9000/bilibili-media/covers/custom/7/new.png");
        row.setDurationSec(120);
        row.setPlayCount(100L);
        row.setLikeCount(3L);
        row.setCategoryId(3L);
        row.setProcessingStatus("COMPLETED");
        row.setCreatedAt(LocalDateTime.of(2026, 11, 29, 10, 0));
        return row;
    }

    private MultipartFile multipart(String filename, String contentType, byte[] content) {
        return new MockMultipartFile("file", filename, contentType, content);
    }

    private BusinessException exceptionOf(Runnable action) {
        try {
            action.run();
        } catch (BusinessException exception) {
            return exception;
        }
        throw new AssertionError("预期抛出 BusinessException");
    }

    private static Stream<Arguments> supportedImages() {
        return Stream.of(
                Arguments.of(jpeg(), "image/jpeg", "jpg"),
                Arguments.of(png(), "image/png", "png"),
                Arguments.of(webp(), "image/webp", "webp"));
    }

    private static byte[] jpeg() {
        return new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0,
                0x00, 0x10, 'J', 'F', 'I', 'F', 0x00, 0x01};
    }

    private static byte[] png() {
        return new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
                0x00, 0x00, 0x00, 0x0D};
    }

    private static byte[] webp() {
        return new byte[]{'R', 'I', 'F', 'F', 0x24, 0x00, 0x00, 0x00, 'W', 'E', 'B', 'P'};
    }
}
