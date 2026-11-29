package com.example.backend.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.backend.common.VideoQualityStatus;
import com.example.backend.entity.VideoQuality;
import com.example.backend.mapper.VideoQualityMapper;
import com.example.backend.service.VideoQualityService;
import com.example.backend.storage.StorageService;
import com.example.backend.vo.VideoQualityVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Comparator;
import java.util.List;

/**
 * 视频清晰度版本服务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VideoQualityServiceImpl implements VideoQualityService {

    private final VideoQualityMapper qualityMapper;

    private final StorageService storageService;

    @Override
    public List<VideoQualityVO> listAvailable(long videoId) {
        return qualityMapper.selectList(Wrappers.<VideoQuality>lambdaQuery()
                        .eq(VideoQuality::getVideoId, videoId)
                        .eq(VideoQuality::getStatus, VideoQualityStatus.COMPLETED.name())
                        .orderByDesc(VideoQuality::getQualityRank))
                .stream()
                .filter(item -> VideoQualityStatus.COMPLETED.name().equals(item.getStatus()))
                .filter(item -> StringUtils.hasText(item.getVideoUrl()))
                .sorted(Comparator.comparing(
                        (VideoQuality item) -> item.getQualityRank() == null ? 0 : item.getQualityRank())
                        .reversed())
                .map(item -> new VideoQualityVO(
                        item.getQualityLabel(),
                        item.getWidth(),
                        item.getHeight(),
                        item.getVideoUrl(),
                        item.getFileSize()))
                .toList();
    }

    @Override
    public void deleteForVideo(long videoId) {
        List<VideoQuality> qualities = qualityMapper.selectList(Wrappers.<VideoQuality>lambdaQuery()
                .eq(VideoQuality::getVideoId, videoId));
        String prefix = "videos/quality/" + videoId + "/";
        for (VideoQuality quality : qualities) {
            String objectKey = quality.getObjectKey();
            if (!StringUtils.hasText(objectKey) || !objectKey.startsWith(prefix)) {
                continue;
            }
            try {
                storageService.delete(objectKey);
            } catch (RuntimeException exception) {
                log.warn("删除视频清晰度文件失败：videoId={}, objectKey={}", videoId, objectKey, exception);
            }
        }
        qualityMapper.delete(Wrappers.<VideoQuality>lambdaQuery()
                .eq(VideoQuality::getVideoId, videoId));
    }
}
