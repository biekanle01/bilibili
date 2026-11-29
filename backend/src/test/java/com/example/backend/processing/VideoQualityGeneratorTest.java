package com.example.backend.processing;

import com.example.backend.common.VideoQualityStatus;
import com.example.backend.entity.VideoQuality;
import com.example.backend.mapper.VideoQualityMapper;
import com.example.backend.storage.StorageService;
import com.example.backend.storage.StoredObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class VideoQualityGeneratorTest {

    @TempDir
    Path tempDir;

    private VideoQualityMapper qualityMapper;
    private FfmpegTranscoder transcoder;
    private StorageService storageService;
    private VideoQualityGenerator generator;

    @BeforeEach
    void setUp() {
        qualityMapper = mock(VideoQualityMapper.class);
        transcoder = mock(FfmpegTranscoder.class);
        storageService = mock(StorageService.class);
        generator = new VideoQualityGenerator(qualityMapper, transcoder, storageService);
        when(qualityMapper.selectList(any())).thenReturn(List.of());
        AtomicInteger ids = new AtomicInteger();
        doAnswer(invocation -> {
            VideoQuality row = invocation.getArgument(0);
            row.setId((long) ids.incrementAndGet());
            return 1;
        }).when(qualityMapper).insert(any(VideoQuality.class));
        doAnswer(invocation -> {
            Path output = invocation.getArgument(1);
            Files.write(output, new byte[]{1, 2, 3});
            return null;
        }).when(transcoder).transcodeQuality(any(Path.class), any(Path.class), anyInt(), eq(false));
        when(storageService.upload(any(Path.class), anyString(), eq("video/mp4"), eq(true)))
                .thenAnswer(invocation -> {
                    String key = invocation.getArgument(1);
                    return new StoredObject(key, "http://minio/" + key, 3, "video/mp4");
                });
    }

    @Test
    void generate_shouldCreateSupportedTiersAndSkipUnsupported() {
        Path output = tempDir.resolve("standard.mp4");

        List<String> keys = generator.generate(
                1L, output, tempDir, new VideoMetadata(10, 1280, 720, "h264", 1));

        assertThat(keys).containsExactly(
                "videos/quality/1/360p.mp4",
                "videos/quality/1/480p.mp4",
                "videos/quality/1/720p.mp4");
        verify(transcoder, times(3)).transcodeQuality(any(Path.class), any(Path.class), anyInt(), eq(false));
        verify(storageService, times(3)).upload(any(Path.class), anyString(), eq("video/mp4"), eq(true));
    }

    @Test
    void generate_shouldKeepOtherVersionsWhenOneTierFails() {
        Path output = tempDir.resolve("standard.mp4");
        doAnswer(invocation -> {
            int target = invocation.getArgument(2);
            if (target == 1080) {
                throw new FfmpegException("模拟 1080P 转码失败");
            }
            Path qualityOutput = invocation.getArgument(1);
            Files.write(qualityOutput, new byte[]{1, 2, 3});
            return null;
        }).when(transcoder).transcodeQuality(any(Path.class), any(Path.class), anyInt(), eq(false));

        List<String> keys = generator.generate(
                1L, output, tempDir, new VideoMetadata(10, 1920, 1080, "h264", 1));

        assertThat(keys).containsExactly(
                "videos/quality/1/360p.mp4",
                "videos/quality/1/480p.mp4",
                "videos/quality/1/720p.mp4");
        verify(qualityMapper).updateById(org.mockito.ArgumentMatchers.<VideoQuality>argThat(
                row -> row != null
                        && "1080P".equals(row.getQualityLabel())
                        && VideoQualityStatus.FAILED.name().equals(row.getStatus())
                        && row.getErrorMessage() != null));
    }

    @Test
    void generate_shouldNotTranscodeWhenSourceBelowLowestTier() {
        List<String> keys = generator.generate(
                1L, tempDir.resolve("standard.mp4"), tempDir,
                new VideoMetadata(10, 320, 240, "h264", 1));

        assertThat(keys).isEmpty();
        verify(transcoder, never()).transcodeQuality(any(Path.class), any(Path.class), anyInt(), eq(false));
        verify(storageService, never()).upload(any(Path.class), anyString(), anyString(), eq(true));
    }

    @Test
    void generate_shouldReuseCompletedVersions() {
        VideoQuality completed = new VideoQuality();
        completed.setVideoId(1L);
        completed.setQualityLabel("720P");
        completed.setQualityRank(720);
        completed.setObjectKey("videos/quality/1/720p.mp4");
        completed.setStatus(VideoQualityStatus.COMPLETED.name());
        when(qualityMapper.selectList(any())).thenReturn(List.of(completed));

        List<String> keys = generator.generate(
                1L, tempDir.resolve("standard.mp4"), tempDir,
                new VideoMetadata(10, 1280, 720, "h264", 1));

        assertThat(keys).containsExactly(
                "videos/quality/1/360p.mp4",
                "videos/quality/1/480p.mp4");
        verify(storageService, times(2)).upload(any(Path.class), anyString(), eq("video/mp4"), eq(true));
    }

    @Test
    void generate_shouldReturnEmptyForInvalidMetadata() {
        assertThat(generator.generate(1L, tempDir.resolve("standard.mp4"), tempDir,
                new VideoMetadata(0, 0, 0, "", 0))).isEmpty();
        verify(storageService, never()).upload(any(Path.class), anyString(), anyString(), eq(true));
    }
}
