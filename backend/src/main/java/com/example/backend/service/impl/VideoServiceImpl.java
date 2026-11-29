package com.example.backend.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.VideoProcessingStatus;
import com.example.backend.common.VideoReviewStatus;
import com.example.backend.common.VideoVisibilityStatus;
import com.example.backend.dto.VideoPageQuery;
import com.example.backend.entity.Video;
import com.example.backend.mapper.VideoCategoryMapper;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.service.VideoService;
import com.example.backend.service.VideoQualityService;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.VideoDetailVO;
import com.example.backend.vo.VideoListItemVO;
import com.example.backend.vo.VideoProcessingStatusVO;
import com.example.backend.vo.VideoQualityVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * 视频业务实现。
 */
@Service
@RequiredArgsConstructor
public class VideoServiceImpl implements VideoService {

    private static final String VIDEO_NOT_FOUND = "视频不存在或已删除";
    private static final String CATEGORY_NOT_FOUND = "分类不存在";
    private static final String SORT_UNSUPPORTED = "sort 仅支持 recommend、latest、most_played";
    private static final Set<String> SUPPORTED_SORTS = Set.of("recommend", "latest", "most_played");

    private final VideoMapper videoMapper;
    private final VideoCategoryMapper categoryMapper;
    private final VideoQualityService videoQualityService;

    @Override
    public PageResult<VideoListItemVO> pageVideos(VideoPageQuery query, Long viewerId) {
        Long categoryId = query.getCategoryId();
        if (categoryId != null && categoryMapper.selectById(categoryId) == null) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, CATEGORY_NOT_FOUND);
        }
        String keyword = query.normalizedKeyword();
        String escapedKeyword = keyword == null ? null : escapeLike(keyword);
        String sort = normalizeSort(query.normalizedSort());

        Page<Video> result = videoMapper.searchVideos(
                new Page<>(query.getPage(), query.getSize()), escapedKeyword, categoryId, sort, viewerId);
        List<VideoListItemVO> list = result.getRecords().stream()
                .map(this::toListItem)
                .toList();
        boolean hasMore = (long) query.getPage() * query.getSize() < result.getTotal();
        return new PageResult<>(list, result.getCurrent(), result.getSize(), result.getTotal(), hasMore);
    }

    @Override
    public VideoDetailVO getVideoDetail(long id) {
        Video video = videoMapper.selectById(id);
        if (!isPubliclyAccessible(video)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }
        return toDetail(video);
    }

    @Override
    @Transactional
    public long incrementPlayCount(long id) {
        int affected = videoMapper.incrementPlayCount(id);
        if (affected == 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }
        Video video = videoMapper.selectById(id);
        if (video == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }
        return video.getPlayCount();
    }

    @Override
    public VideoProcessingStatusVO getProcessingStatus(long id) {
        Video video = videoMapper.selectById(id);
        if (video == null || isHiddenOrRejected(video)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }
        return new VideoProcessingStatusVO(video.getProcessingStatus(), video.getProcessingError());
    }

    @Override
    public List<VideoQualityVO> listVideoQualities(long id) {
        Video video = videoMapper.selectById(id);
        if (!isPubliclyAccessible(video)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }
        return videoQualityService.listAvailable(id);
    }

    /**
     * 公开可访问：已处理完成、未被管理员下架且审核通过。历史数据字段为空时按可见处理。
     */
    private boolean isPubliclyAccessible(Video video) {
        return video != null
                && VideoProcessingStatus.COMPLETED.name().equals(video.getProcessingStatus())
                && !isHiddenOrRejected(video);
    }

    private boolean isHiddenOrRejected(Video video) {
        return VideoVisibilityStatus.HIDDEN.name().equals(video.getVisibilityStatus())
                || VideoReviewStatus.REJECTED.name().equals(video.getReviewStatus());
    }

    /**
     * 转义 LIKE 通配符，使用 '/' 作为转义符，避免用户输入被当作通配符。
     */    private String escapeLike(String value) {
        return value.replace("/", "//")
                .replace("%", "/%")
                .replace("_", "/_");
    }

    private String normalizeSort(String sort) {
        if (!SUPPORTED_SORTS.contains(sort)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, SORT_UNSUPPORTED);
        }
        return sort;
    }

    private VideoListItemVO toListItem(Video video) {
        return new VideoListItemVO(
                String.valueOf(video.getId()),
                video.getTitle(),
                video.getCoverUrl(),
                video.getDurationSec(),
                video.getPlayCount(),
                video.getUpName(),
                video.getCreatedAt());
    }

    private VideoDetailVO toDetail(Video video) {
        return new VideoDetailVO(
                String.valueOf(video.getId()),
                video.getUserId() == null ? null : String.valueOf(video.getUserId()),
                video.getTitle(),
                video.getCoverUrl(),
                video.getVideoUrl(),
                video.getDurationSec(),
                video.getPlayCount(),
                video.getUpName(),
                video.getDescription(),
                video.getCreatedAt(),
                videoQualityService.listAvailable(video.getId()));
    }
}
