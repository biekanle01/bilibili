package com.example.backend.processing;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.backend.common.VideoQualityStatus;
import com.example.backend.entity.VideoQuality;
import com.example.backend.mapper.VideoQualityMapper;
import com.example.backend.storage.StorageService;
import com.example.backend.storage.StoredObject;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 多清晰度转码生成器。
 *
 * <p>基于已标准化的播放文件生成各档清晰度；单个版本失败只标记该版本，
 * 不影响其他版本与视频主流程。已成功生成的版本会被复用，避免重复转码。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VideoQualityGenerator {

    private static final int MAX_ERROR_LENGTH = 1000;

    private final VideoQualityMapper qualityMapper;

    private final FfmpegTranscoder transcoder;

    private final StorageService storageService;

    /**
     * 生成可用的清晰度版本。
     *
     * @return 本次新上传的对象 Key，用于视频删除时的回滚清理
     */
    public List<String> generate(long videoId, Path standardizedOutput, Path workDir, VideoMetadata metadata) {
        List<QualityTarget> targets = QualityLadder.resolve(metadata.width(), metadata.height());
        if (targets.isEmpty()) {
            return List.of();
        }
        Map<String, VideoQuality> existing = existingByLabel(videoId);
        List<String> uploadedKeys = new ArrayList<>();
        for (QualityTarget target : targets) {
            VideoQuality row = existing.get(target.label());
            if (row != null
                    && VideoQualityStatus.COMPLETED.name().equals(row.getStatus())
                    && StringUtils.hasText(row.getObjectKey())) {
                continue;
            }
            String objectKey = objectKey(videoId, target);
            try {
                row = markProcessing(videoId, target, row, objectKey);
                Path output = workDir.resolve("quality-" + target.label() + ".mp4");
                transcoder.transcodeQuality(
                        standardizedOutput, output, target.targetShortSide(), target.portrait());
                FfmpegTranscoder.requirePositiveSize(output, target.label() + " 视频");
                StoredObject stored = storageService.upload(output, objectKey, "video/mp4", true);
                markCompleted(row, target, stored);
                uploadedKeys.add(objectKey);
            } catch (Exception exception) {
                String reason = sanitize(exception);
                markFailed(row, reason);
                log.warn("清晰度生成失败：videoId={}, quality={}, reason={}", videoId, target.label(), reason);
            }
        }
        return uploadedKeys;
    }

    private Map<String, VideoQuality> existingByLabel(long videoId) {
        Map<String, VideoQuality> result = new HashMap<>();
        for (VideoQuality quality : qualityMapper.selectList(Wrappers.<VideoQuality>lambdaQuery()
                .eq(VideoQuality::getVideoId, videoId))) {
            if (StringUtils.hasText(quality.getQualityLabel())) {
                result.put(quality.getQualityLabel(), quality);
            }
        }
        return result;
    }

    private VideoQuality markProcessing(long videoId, QualityTarget target, VideoQuality row, String objectKey) {
        if (row == null) {
            row = new VideoQuality();
            row.setVideoId(videoId);
            row.setQualityLabel(target.label());
            row.setQualityRank(target.rank());
            row.setWidth(target.width());
            row.setHeight(target.height());
            row.setObjectKey(objectKey);
            row.setStatus(VideoQualityStatus.PROCESSING.name());
            qualityMapper.insert(row);
            return row;
        }
        row.setQualityRank(target.rank());
        row.setWidth(target.width());
        row.setHeight(target.height());
        row.setObjectKey(objectKey);
        row.setStatus(VideoQualityStatus.PROCESSING.name());
        row.setErrorMessage(null);
        qualityMapper.updateById(row);
        return row;
    }

    private void markCompleted(VideoQuality row, QualityTarget target, StoredObject stored) {
        row.setQualityRank(target.rank());
        row.setWidth(target.width());
        row.setHeight(target.height());
        row.setObjectKey(stored.objectKey());
        row.setVideoUrl(stored.publicUrl());
        row.setFileSize(stored.size());
        row.setStatus(VideoQualityStatus.COMPLETED.name());
        row.setErrorMessage(null);
        qualityMapper.updateById(row);
    }

    private void markFailed(VideoQuality row, String reason) {
        if (row == null || row.getId() == null) {
            return;
        }
        row.setStatus(VideoQualityStatus.FAILED.name());
        row.setErrorMessage(reason);
        row.setVideoUrl(null);
        qualityMapper.updateById(row);
    }

    private String objectKey(long videoId, QualityTarget target) {
        return "videos/quality/" + videoId + "/"
                + target.label().toLowerCase(Locale.ROOT) + ".mp4";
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
