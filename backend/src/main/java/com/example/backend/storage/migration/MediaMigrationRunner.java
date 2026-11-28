package com.example.backend.storage.migration;

import com.example.backend.storage.StorageService;
import com.example.backend.storage.StoredObject;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 本地媒体迁移任务：将视频与封面上传到 MinIO。
 * 仅在 media.migration.enabled=true 时执行，由 IDEA 运行配置「Minio Migrate」触发。
 */
@Slf4j
@Component
@Order(10)
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "media.migration", name = "enabled", havingValue = "true")
public class MediaMigrationRunner implements ApplicationRunner {

    private static final int VIDEO_COUNT = 12;

    private static final String VIDEO_CONTENT_TYPE = "video/mp4";

    private final StorageService storageService;

    private final MediaMigrationProperties properties;

    @Override
    public void run(ApplicationArguments args) {
        Path assetsRoot = Paths.get(properties.getAssetsDir()).toAbsolutePath().normalize();
        List<MediaFile> mediaFiles = resolveMediaFiles(assetsRoot);
        validateAllPresent(mediaFiles);
        storageService.ensureReady();

        int uploaded = 0;
        for (MediaFile mediaFile : mediaFiles) {
            StoredObject storedObject = storageService.upload(
                    mediaFile.path(), mediaFile.objectKey(), mediaFile.contentType(), true);
            if (!storageService.exists(mediaFile.objectKey())) {
                throw new IllegalStateException("对象上传后校验失败：" + mediaFile.objectKey());
            }
            uploaded += 1;
            log.info("已上传 {}/{}：{}（{} 字节）",
                    uploaded, mediaFiles.size(), storedObject.objectKey(), storedObject.size());
        }
        log.info("媒体迁移上传完成，共 {} 个对象；启动 Backend 触发 Flyway V3 更新数据库 URL。", uploaded);
    }

    private List<MediaFile> resolveMediaFiles(Path assetsRoot) {
        Path videoSource = resolveVideoSource(assetsRoot);
        Path coverSource = resolveCoverSource(assetsRoot);
        List<MediaFile> mediaFiles = new ArrayList<>(VIDEO_COUNT * 2);
        for (int id = 1; id <= VIDEO_COUNT; id += 1) {
            Path videoPath = videoSource != null
                    ? videoSource
                    : assetsRoot.resolve("videos").resolve(id + ".mp4");
            mediaFiles.add(new MediaFile(videoPath, "videos/" + id + ".mp4", VIDEO_CONTENT_TYPE));

            Path coverPath = coverSource != null
                    ? coverSource
                    : assetsRoot.resolve("covers").resolve(id + ".jpg");
            mediaFiles.add(new MediaFile(coverPath, "covers/" + id, coverContentType(coverPath)));
        }
        return mediaFiles;
    }

    private Path resolveVideoSource(Path assetsRoot) {
        Path configured = resolveSource(properties.getVideoSource());
        if (configured != null) {
            return configured;
        }
        Path singleFile = assetsRoot.resolve("video.mp4");
        return Files.isRegularFile(singleFile) ? singleFile : null;
    }

    private Path resolveCoverSource(Path assetsRoot) {
        Path configured = resolveSource(properties.getCoverSource());
        if (configured != null) {
            return configured;
        }
        for (String fileName : List.of("cover.jpg", "cover.jpeg", "cover.png", "cover.webp")) {
            Path candidate = assetsRoot.resolve(fileName);
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private Path resolveSource(String source) {
        if (!StringUtils.hasText(source)) {
            return null;
        }
        return Paths.get(source).toAbsolutePath().normalize();
    }

    private String coverContentType(Path coverPath) {
        String fileName = coverPath.getFileName() == null ? "" : coverPath.getFileName().toString();
        int dotIndex = fileName.lastIndexOf('.');
        String extension = dotIndex < 0 ? "" : fileName.substring(dotIndex + 1).toLowerCase(Locale.ROOT);
        return switch (extension) {
            case "png" -> "image/png";
            case "webp" -> "image/webp";
            default -> "image/jpeg";
        };
    }

    private void validateAllPresent(List<MediaFile> mediaFiles) {
        Set<Path> uniquePaths = mediaFiles.stream()
                .map(MediaFile::path)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        List<String> invalid = new ArrayList<>();
        for (Path path : uniquePaths) {
            if (!Files.isRegularFile(path) || !Files.isReadable(path)) {
                invalid.add(path.toString());
                continue;
            }
            try {
                if (Files.size(path) <= 0) {
                    invalid.add(path + "（空文件）");
                }
            } catch (IOException exception) {
                invalid.add(path + "（不可读）");
            }
        }
        if (!invalid.isEmpty()) {
            throw new IllegalStateException(
                    "媒体迁移中止，以下文件缺失、不可读或为空：" + String.join(", ", invalid));
        }
    }

    private record MediaFile(Path path, String objectKey, String contentType) {
    }
}
