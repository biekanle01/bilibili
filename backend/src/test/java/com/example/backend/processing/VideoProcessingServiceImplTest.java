package com.example.backend.processing;

import com.example.backend.common.VideoProcessingStatus;
import com.example.backend.config.MinioProperties;
import com.example.backend.config.ProcessingProperties;
import com.example.backend.entity.Video;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.service.VideoQualityService;
import com.example.backend.storage.StorageService;
import com.example.backend.storage.StoredObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VideoProcessingServiceImplTest {

    @TempDir
    Path tempDir;

    private VideoMapper videoMapper;
    private StorageService storageService;
    private VideoProbe videoProbe;
    private FfmpegTranscoder transcoder;
    private VideoQualityGenerator qualityGenerator;
    private VideoQualityService qualityService;
    private ProcessingProperties properties;
    private VideoProcessingServiceImpl service;

    @BeforeEach
    void setUp() {
        videoMapper = mock(VideoMapper.class);
        storageService = mock(StorageService.class);
        videoProbe = mock(VideoProbe.class);
        transcoder = mock(FfmpegTranscoder.class);
        qualityGenerator = mock(VideoQualityGenerator.class);
        qualityService = mock(VideoQualityService.class);
        properties = new ProcessingProperties();
        properties.setWorkDir(tempDir.toString());
        properties.setTimeoutSeconds(60);
        MinioProperties minioProperties = new MinioProperties();
        minioProperties.setBucket("bilibili-media");
        service = new VideoProcessingServiceImpl(
                videoMapper, storageService, videoProbe, transcoder, qualityGenerator, qualityService,
                properties, minioProperties);
    }

    @Test
    void process_shouldCompleteVideoWithProcessedUrlAndMetadata() throws Exception {
        Video video = processingVideo();
        when(videoMapper.selectById(1L)).thenReturn(video);
        when(storageService.download("videos/uploads/7/u1.mp4"))
                .thenReturn(new ByteArrayInputStream(new byte[]{1, 2, 3}));
        when(videoProbe.probe(any())).thenReturn(
                new VideoMetadata(12.6, 1280, 720, "h264", 3));
        writeOutputs();
        when(storageService.upload(any(Path.class), anyString(), eq("video/mp4"), eq(false)))
                .thenReturn(new StoredObject("videos/processed/1/a.mp4", "http://minio/a.mp4", 500, "video/mp4"));
        when(storageService.upload(any(Path.class), anyString(), eq("image/jpeg"), eq(false)))
                .thenReturn(new StoredObject("covers/generated/1/a.jpg", "http://minio/a.jpg", 100, "image/jpeg"));
        when(videoMapper.markProcessingCompleted(eq(1L), anyString(), anyString(),
                eq(13), eq(1280), eq(720), eq("h264"), eq(500L))).thenReturn(1);

        service.process(1L);

        verify(videoMapper).markProcessingCompleted(1L, "http://minio/a.mp4", "http://minio/a.jpg",
                13, 1280, 720, "h264", 500L);
        verify(videoMapper, never()).markProcessingFailed(anyLong(), anyString());
    }

    @Test
    void process_shouldFailWhenSourceObjectKeyMissing() {
        Video video = processingVideo();
        video.setSourceObjectKey(null);
        when(videoMapper.selectById(1L)).thenReturn(video);

        service.process(1L);

        verify(storageService, never()).download(anyString());
        verify(videoMapper).markProcessingFailed(1L, "缺少原始视频对象，无法处理");
    }

    @Test
    void process_shouldSkipWhenNotProcessing() {
        Video video = processingVideo();
        video.setProcessingStatus(VideoProcessingStatus.COMPLETED.name());
        when(videoMapper.selectById(1L)).thenReturn(video);

        service.process(1L);

        verify(storageService, never()).download(anyString());
        verify(videoMapper, never()).markProcessingFailed(anyLong(), anyString());
    }

    @Test
    void process_shouldFailWhenProbeFailsAndNeverUpload() {
        Video video = processingVideo();
        when(videoMapper.selectById(1L)).thenReturn(video);
        when(storageService.download(anyString()))
                .thenReturn(new ByteArrayInputStream(new byte[]{1}));
        when(videoProbe.probe(any())).thenThrow(new FfmpegException("无法读取视频时长"));

        service.process(1L);

        ArgumentCaptor<String> error = ArgumentCaptor.forClass(String.class);
        verify(videoMapper).markProcessingFailed(eq(1L), error.capture());
        assertThat(error.getValue()).contains("无法读取视频时长");
        verify(storageService, never()).upload(any(Path.class), anyString(), anyString(), eq(false));
    }

    @Test
    void process_shouldCleanProducedObjectsWhenCompletionUpdateFails() throws Exception {
        Video video = processingVideo();
        when(videoMapper.selectById(1L)).thenReturn(video);
        when(storageService.download(anyString()))
                .thenReturn(new ByteArrayInputStream(new byte[]{1}));
        when(videoProbe.probe(any())).thenReturn(new VideoMetadata(5, 640, 360, "h264", 1));
        writeOutputs();
        when(storageService.upload(any(Path.class), anyString(), eq("video/mp4"), eq(false)))
                .thenReturn(new StoredObject("processed.mp4", "http://minio/p.mp4", 100, "video/mp4"));
        when(storageService.upload(any(Path.class), anyString(), eq("image/jpeg"), eq(false)))
                .thenReturn(new StoredObject("cover.jpg", "http://minio/c.jpg", 10, "image/jpeg"));
        when(videoMapper.markProcessingCompleted(eq(1L), anyString(), anyString(),
                anyInt(), anyInt(), anyInt(), anyString(), anyLong()))
                .thenReturn(0);

        service.process(1L);

        verify(storageService).delete(org.mockito.ArgumentMatchers.argThat(
                key -> key != null && key.startsWith("videos/processed/1/")));
        verify(storageService).delete(org.mockito.ArgumentMatchers.argThat(
                key -> key != null && key.startsWith("covers/generated/1/")));
    }

    @Test
    void process_shouldFailWhenDownloadFails() {
        Video video = processingVideo();
        when(videoMapper.selectById(1L)).thenReturn(video);
        when(storageService.download(anyString())).thenThrow(new RuntimeException("minio down"));

        service.process(1L);

        ArgumentCaptor<String> error = ArgumentCaptor.forClass(String.class);
        verify(videoMapper).markProcessingFailed(eq(1L), error.capture());
        assertThat(error.getValue()).contains("minio down");
    }

    private Video processingVideo() {
        Video video = new Video();
        video.setId(1L);
        video.setSourceObjectKey("videos/uploads/7/u1.mp4");
        video.setProcessingStatus(VideoProcessingStatus.PROCESSING.name());
        return video;
    }

    private void writeOutputs() {
        doAnswer(invocation -> {
            Path output = invocation.getArgument(1);
            Files.write(output, new byte[]{9, 9, 9});
            return null;
        }).when(transcoder).transcode(any(Path.class), any(Path.class));
        doAnswer(invocation -> {
            Path cover = invocation.getArgument(1);
            Files.write(cover, new byte[]{8, 8});
            return null;
        }).when(transcoder).generateCover(any(Path.class), any(Path.class), any(Double.class));
    }
}
