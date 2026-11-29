package com.example.backend.service.impl;

import com.example.backend.common.VideoQualityStatus;
import com.example.backend.entity.VideoQuality;
import com.example.backend.mapper.VideoQualityMapper;
import com.example.backend.storage.StorageService;
import com.example.backend.vo.VideoQualityVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VideoQualityServiceImplTest {

    @Mock
    private VideoQualityMapper qualityMapper;

    @Mock
    private StorageService storageService;

    @InjectMocks
    private VideoQualityServiceImpl service;

    @Test
    void listAvailable_shouldOnlyReturnCompletedAndPlayableVersions() {
        when(qualityMapper.selectList(any())).thenReturn(List.of(
                quality("720P", 720, "http://minio/720.mp4", VideoQualityStatus.COMPLETED),
                quality("1080P", 1080, "http://minio/1080.mp4", VideoQualityStatus.COMPLETED),
                quality("480P", 480, null, VideoQualityStatus.COMPLETED),
                quality("360P", 360, "http://minio/360.mp4", VideoQualityStatus.FAILED)));

        List<VideoQualityVO> result = service.listAvailable(1L);

        assertThat(result).extracting(VideoQualityVO::label).containsExactly("1080P", "720P");
    }

    @Test
    void deleteForVideo_shouldOnlyDeleteOwnedObjects() {
        VideoQuality own = quality("720P", 720, "http://minio/720.mp4", VideoQualityStatus.COMPLETED);
        own.setObjectKey("videos/quality/1/720p.mp4");
        VideoQuality foreign = quality("480P", 480, "http://minio/x.mp4", VideoQualityStatus.COMPLETED);
        foreign.setObjectKey("videos/quality/2/480p.mp4");
        when(qualityMapper.selectList(any())).thenReturn(List.of(own, foreign));

        service.deleteForVideo(1L);

        verify(storageService).delete("videos/quality/1/720p.mp4");
        verify(storageService, never()).delete("videos/quality/2/480p.mp4");
        verify(qualityMapper).delete(any());
    }

    private VideoQuality quality(String label, int rank, String url, VideoQualityStatus status) {
        VideoQuality quality = new VideoQuality();
        quality.setVideoId(1L);
        quality.setQualityLabel(label);
        quality.setQualityRank(rank);
        quality.setVideoUrl(url);
        quality.setStatus(status.name());
        quality.setWidth(rank);
        quality.setHeight(rank);
        quality.setFileSize(100L);
        return quality;
    }
}
