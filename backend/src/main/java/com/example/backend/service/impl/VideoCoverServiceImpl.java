package com.example.backend.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.ImageTypeDetector;
import com.example.backend.config.MinioProperties;
import com.example.backend.config.ProcessingProperties;
import com.example.backend.dto.VideoManagementRow;
import com.example.backend.entity.Video;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.processing.FfmpegException;
import com.example.backend.processing.FfmpegTranscoder;
import com.example.backend.service.VideoCoverService;
import com.example.backend.storage.StorageService;
import com.example.backend.storage.StoredObject;
import com.example.backend.vo.CoverUploadVO;
import com.example.backend.vo.VideoManagementVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * 视频封面实现：复用图片魔数校验与 MinIO 存储，自定义封面优先于自动封面。
 */
@Slf4j
@Service
public class VideoCoverServiceImpl implements VideoCoverService {

    private static final String CUSTOM_COVER_PREFIX = "covers/custom/";
    private static final String VIDEO_NOT_FOUND = "视频不存在或已删除";
    private static final String NO_PERMISSION = "无权操作该视频";
    private static final String PROCESSING_NOT_EDITABLE = "视频处理中，暂不能修改封面";
    private static final String EMPTY_FILE = "file: 封面文件不能为空";
    private static final String FRAME_NOT_AVAILABLE = "视频尚不可截取封面";
    private static final String TIME_OUT_OF_RANGE = "timeSec: 截取时间超出视频时长";

    private final VideoMapper videoMapper;
    private final StorageService storageService;
    private final MinioProperties minioProperties;
    private final FfmpegTranscoder transcoder;
    private final ProcessingProperties processingProperties;
    private final long maxCoverSizeBytes;

    public VideoCoverServiceImpl(VideoMapper videoMapper,
                                 StorageService storageService,
                                 MinioProperties minioProperties,
                                 FfmpegTranscoder transcoder,
                                 ProcessingProperties processingProperties,
                                 @Value("${app.video.cover.max-size-bytes:5242880}") long maxCoverSizeBytes) {
        this.videoMapper = videoMapper;
        this.storageService = storageService;
        this.minioProperties = minioProperties;
        this.transcoder = transcoder;
        this.processingProperties = processingProperties;
        this.maxCoverSizeBytes = maxCoverSizeBytes;
    }

    @Override
    public CoverUploadVO uploadDraftCover(long userId, MultipartFile file) {
        StoredObject stored = storeMultipartCover(userId, file);
        return new CoverUploadVO(stored.publicUrl());
    }

    @Override
    public VideoManagementVO replaceCover(long userId, long videoId, MultipartFile file) {
        Video video = requireOwnedEditableVideo(userId, videoId);
        StoredObject stored = storeMultipartCover(userId, file);
        return applyCover(video, stored);
    }

    @Override
    public VideoManagementVO extractFrameCover(long userId, long videoId, int timeSec) {
        Video video = requireOwnedEditableVideo(userId, videoId);
        if (timeSec < 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "timeSec: 截取时间不能小于 0");
        }
        if (video.getDurationSec() != null && video.getDurationSec() > 0
                && timeSec > video.getDurationSec()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, TIME_OUT_OF_RANGE);
        }
        String sourceKey = objectKeyOf(video.getVideoUrl());
        if (sourceKey == null && StringUtils.hasText(video.getSourceObjectKey())) {
            sourceKey = video.getSourceObjectKey();
        }
        if (sourceKey == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, FRAME_NOT_AVAILABLE);
        }

        Path workDir = null;
        try {
            workDir = createWorkDir();
            Path source = workDir.resolve("source.mp4");
            try (InputStream input = storageService.download(sourceKey)) {
                Files.copy(input, source, StandardCopyOption.REPLACE_EXISTING);
            }
            Path frame = workDir.resolve("cover.jpg");
            transcoder.generateCoverAt(source, frame, timeSec);
            FfmpegTranscoder.requirePositiveSize(frame, "视频封面");
            StoredObject stored = storePathCover(userId, frame, "jpg", "image/jpeg");
            return applyCover(video, stored);
        } catch (FfmpegException exception) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "封面截取失败，请更换时间点后重试");
        } catch (IOException exception) {
            log.error("封面截取临时文件处理失败：videoId={}", videoId, exception);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "封面截取失败，请稍后重试");
        } finally {
            deleteRecursively(workDir);
        }
    }

    private StoredObject storeMultipartCover(long userId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, EMPTY_FILE);
        }
        if (file.getSize() > maxCoverSizeBytes) {
            throw new BusinessException(ErrorCode.COVER_TOO_LARGE);
        }
        ImageTypeDetector.ImageType imageType = detectImageType(file);
        if (imageType == null) {
            throw new BusinessException(ErrorCode.COVER_TYPE_UNSUPPORTED);
        }

        Path temporaryFile = null;
        try {
            temporaryFile = Files.createTempFile("cover-", "." + imageType.extension());
            try (InputStream input = file.getInputStream()) {
                Files.copy(input, temporaryFile, StandardCopyOption.REPLACE_EXISTING);
            }
            return storePathCover(userId, temporaryFile, imageType.extension(), imageType.contentType());
        } catch (IOException exception) {
            log.error("封面临时文件处理失败：userId={}", userId, exception);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "封面上传失败，请稍后重试");
        } finally {
            deleteQuietly(temporaryFile);
        }
    }

    private StoredObject storePathCover(long userId, Path file, String extension, String contentType) {
        String objectKey = CUSTOM_COVER_PREFIX + userId + "/" + UUID.randomUUID() + "." + extension;
        return storageService.upload(file, objectKey, contentType, false);
    }

    /**
     * 先写入数据库，再清理旧封面；任何更新失败都删除新对象，保留数据库原封面。
     */
    private VideoManagementVO applyCover(Video video, StoredObject stored) {
        int affected;
        try {
            affected = videoMapper.updateVideoCover(video.getId(), video.getUserId(), stored.publicUrl());
        } catch (RuntimeException exception) {
            deleteQuietly(stored.objectKey());
            throw exception;
        }
        if (affected == 0) {
            deleteQuietly(stored.objectKey());
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }

        deleteOldCustomCover(video, stored.objectKey());

        VideoManagementRow row = videoMapper.selectManagedVideo(video.getId(), video.getUserId());
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }
        return toVO(row);
    }

    /**
     * 只清理当前用户命名空间下的旧自定义封面，且确认没有其他视频引用。
     */
    private void deleteOldCustomCover(Video video, String newObjectKey) {
        String oldObjectKey = objectKeyOf(video.getCoverUrl());
        if (oldObjectKey == null || oldObjectKey.equals(newObjectKey)) {
            return;
        }
        if (!oldObjectKey.startsWith(CUSTOM_COVER_PREFIX + video.getUserId() + "/")) {
            return;
        }
        if (isCoverReferencedElsewhere(video)) {
            return;
        }
        try {
            storageService.delete(oldObjectKey);
        } catch (RuntimeException exception) {
            log.warn("旧封面删除失败，保留数据库封面地址：objectKey={}", oldObjectKey, exception);
        }
    }

    private boolean isCoverReferencedElsewhere(Video video) {
        if (!StringUtils.hasText(video.getCoverUrl())) {
            return false;
        }
        Long count = videoMapper.selectCount(Wrappers.<Video>lambdaQuery()
                .eq(Video::getCoverUrl, video.getCoverUrl())
                .ne(Video::getId, video.getId()));
        return count != null && count > 0;
    }

    private Video requireOwnedEditableVideo(long userId, long videoId) {
        Video video = videoMapper.selectById(videoId);
        if (video == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }
        if (video.getUserId() == null || !Objects.equals(video.getUserId(), userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, NO_PERMISSION);
        }
        if ("PROCESSING".equals(video.getProcessingStatus())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, PROCESSING_NOT_EDITABLE);
        }
        return video;
    }

    private ImageTypeDetector.ImageType detectImageType(MultipartFile file) {
        try (InputStream input = file.getInputStream()) {
            return ImageTypeDetector.detect(input.readNBytes(12));
        } catch (IOException exception) {
            log.error("封面文件读取失败", exception);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "封面上传失败，请稍后重试");
        }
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

    private Path createWorkDir() {
        try {
            Path root = StringUtils.hasText(processingProperties.getWorkDir())
                    ? Paths.get(processingProperties.getWorkDir())
                    : Paths.get(System.getProperty("java.io.tmpdir"), "bilibili-cover");
            Files.createDirectories(root);
            return Files.createTempDirectory(root, "cover-frame-");
        } catch (IOException exception) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "封面截取失败，请稍后重试");
        }
    }

    private void deleteQuietly(Path file) {
        if (file == null) {
            return;
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException exception) {
            log.warn("临时封面文件删除失败：path={}", file, exception);
        }
    }

    private void deleteQuietly(String objectKey) {
        try {
            storageService.delete(objectKey);
        } catch (RuntimeException exception) {
            log.warn("新封面对象清理失败：objectKey={}", objectKey, exception);
        }
    }

    private void deleteRecursively(Path directory) {
        if (directory == null) {
            return;
        }
        try (Stream<Path> paths = Files.walk(directory)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException exception) {
                    log.warn("删除封面临时文件失败：{}", path, exception);
                }
            });
        } catch (IOException exception) {
            log.warn("清理封面临时目录失败：{}", directory, exception);
        }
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
