package com.example.backend.processing;

import com.example.backend.common.VideoProcessingStatus;
import com.example.backend.config.MinioProperties;
import com.example.backend.config.ProcessingProperties;
import com.example.backend.entity.Video;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.service.VideoQualityService;
import com.example.backend.storage.StorageService;
import com.example.backend.storage.StoredObject;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * 视频处理实现：所有关键步骤成功后才会标记 COMPLETED。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VideoProcessingServiceImpl implements VideoProcessingService {

    private static final int MAX_ERROR_LENGTH = 1000;

    private final VideoMapper videoMapper;

    private final StorageService storageService;

    private final VideoProbe videoProbe;

    private final FfmpegTranscoder transcoder;

    private final VideoQualityGenerator qualityGenerator;

    private final VideoQualityService qualityService;

    private final ProcessingProperties properties;

    private final MinioProperties minioProperties;

    @Override
    public void process(long videoId) {
        Video video = videoMapper.selectById(videoId);
        if (video == null
                || !VideoProcessingStatus.PROCESSING.name().equals(video.getProcessingStatus())) {
            return;
        }
        if (!StringUtils.hasText(video.getSourceObjectKey())) {
            videoMapper.markProcessingFailed(videoId, "缺少原始视频对象，无法处理");
            return;
        }

        Path workDir = null;
        String processedKey = null;
        String coverKey = null;
        boolean processedUploaded = false;
        boolean coverUploaded = false;
        try {
            workDir = createWorkDir(videoId);
            Path source = workDir.resolve("source.mp4");
            try (InputStream input = storageService.download(video.getSourceObjectKey())) {
                Files.copy(input, source, StandardCopyOption.REPLACE_EXISTING);
            }
            if (!Files.isRegularFile(source) || Files.size(source) <= 0) {
                throw new FfmpegException("原始视频文件为空");
            }

            VideoMetadata metadata = videoProbe.probe(source);

            Path output = workDir.resolve("output.mp4");
            transcoder.transcode(source, output);
            FfmpegTranscoder.requirePositiveSize(output, "标准播放视频");

            // 自定义封面优先：已设置用户封面时不再生成自动封面，避免覆盖用户选择。
            boolean keepCustomCover = isCustomCover(video.getCoverUrl());
            String suffix = UUID.randomUUID().toString().replace("-", "");
            processedKey = "videos/processed/" + videoId + "/" + suffix + ".mp4";
            StoredObject processed = storageService.upload(
                    output, processedKey, "video/mp4", false);
            processedUploaded = true;

            StoredObject coverObject = null;
            if (!keepCustomCover) {
                Path cover = workDir.resolve("cover.jpg");
                transcoder.generateCover(source, cover, metadata.durationSeconds());
                FfmpegTranscoder.requirePositiveSize(cover, "视频封面");
                coverKey = "covers/generated/" + videoId + "/" + suffix + ".jpg";
                coverObject = storageService.upload(cover, coverKey, "image/jpeg", false);
                coverUploaded = true;
            }

            int durationSec = (int) Math.max(1, Math.round(metadata.durationSeconds()));
            qualityGenerator.generate(videoId, output, workDir, metadata);
            int affected = videoMapper.markProcessingCompleted(
                    videoId,
                    processed.publicUrl(),
                    coverObject == null ? null : coverObject.publicUrl(),
                    durationSec,
                    metadata.width(),
                    metadata.height(),
                    metadata.codec(),
                    processed.size());
            if (affected == 0) {
                safeDelete(processedKey);
                safeDelete(coverKey);
                qualityService.deleteForVideo(videoId);
                log.warn("视频处理结果更新失败，视频可能已被删除：videoId={}", videoId);
            } else {
                deletePreviousOutputs(video);
            }
        } catch (Exception exception) {
            if (processedUploaded) {
                safeDelete(processedKey);
            }
            if (coverUploaded) {
                safeDelete(coverKey);
            }
            String reason = sanitize(exception);
            videoMapper.markProcessingFailed(videoId, reason);
            log.error("视频处理失败：videoId={}, reason={}", videoId, reason, exception);
        } finally {
            deleteRecursively(workDir);
        }
    }

    private Path createWorkDir(long videoId) {
        try {
            Path root = StringUtils.hasText(properties.getWorkDir())
                    ? Paths.get(properties.getWorkDir())
                    : Paths.get(System.getProperty("java.io.tmpdir"), "bilibili-processing");
            Files.createDirectories(root);
            return Files.createTempDirectory(root, "video-" + videoId + "-");
        } catch (Exception exception) {
            throw new FfmpegException("无法创建视频处理临时目录", exception);
        }
    }

    private void safeDelete(String objectKey) {
        if (objectKey == null) {
            return;
        }
        try {
            storageService.delete(objectKey);
        } catch (RuntimeException exception) {
            log.warn("清理处理产物失败：objectKey={}", objectKey, exception);
        }
    }

    /**
     * 重新处理时清理该视频旧的转码/封面对象，仅匹配本视频命名前缀，避免误删。
     */
    private boolean isCustomCover(String coverUrl) {
        return coverUrl != null && coverUrl.contains("/covers/custom/");
    }

    private void deletePreviousOutputs(Video video) {
        deleteIfOwned(video.getVideoUrl(), "videos/processed/" + video.getId() + "/");
        deleteIfOwned(video.getCoverUrl(), "covers/generated/" + video.getId() + "/");
    }

    private void deleteIfOwned(String publicUrl, String keyPrefix) {
        if (publicUrl == null) {
            return;
        }
        String marker = "/" + minioProperties.getBucket() + "/" + keyPrefix;
        int index = publicUrl.indexOf(marker);
        if (index < 0) {
            return;
        }
        safeDelete(keyPrefix + publicUrl.substring(index + marker.length()));
    }

    private void deleteRecursively(Path directory) {
        if (directory == null) {
            return;
        }
        try (Stream<Path> paths = Files.walk(directory)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (Exception exception) {
                    log.warn("删除临时文件失败：{}", path, exception);
                }
            });
        } catch (Exception exception) {
            log.warn("清理临时目录失败：{}", directory, exception);
        }
    }

    private String sanitize(Exception exception) {
        String message = exception.getMessage();
        if (!StringUtils.hasText(message)) {
            message = exception.getClass().getSimpleName();
        }
        String singleLine = message.replaceAll("\\s+", " ").trim();
        if (singleLine.length() > MAX_ERROR_LENGTH) {
            singleLine = singleLine.substring(0, MAX_ERROR_LENGTH);
        }
        return singleLine;
    }
}
