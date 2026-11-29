package com.example.backend.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.VideoProcessingStatus;
import com.example.backend.entity.Video;
import com.example.backend.entity.VideoFavorite;
import com.example.backend.mapper.VideoFavoriteMapper;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.service.UserFavoriteFolderService;
import com.example.backend.service.VideoFavoriteService;
import com.example.backend.vo.FavoriteStatusVO;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.VideoListItemVO;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * <p>
 * 视频收藏表 服务实现类
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
@Service
@RequiredArgsConstructor
public class VideoFavoriteServiceImpl extends ServiceImpl<VideoFavoriteMapper, VideoFavorite> implements VideoFavoriteService {

    private static final String VIDEO_NOT_FOUND = "视频不存在或已删除";
    private static final String FAVORITE_NOT_FOUND = "收藏记录不存在";

    private final VideoFavoriteMapper favoriteMapper;

    private final VideoMapper videoMapper;

    private final UserFavoriteFolderService folderService;

    @Override
    public FavoriteStatusVO getStatus(long videoId, Long userId) {
        requireVideo(videoId);
        Long folderId = userId == null ? null : favoriteMapper.selectActiveFolderId(userId, videoId);
        return new FavoriteStatusVO(
                folderId != null,
                favoriteMapper.countByVideoId(videoId),
                folderId == null ? null : String.valueOf(folderId));
    }

    @Override
    @Transactional
    public FavoriteStatusVO favorite(long videoId, long userId, Long folderId) {
        requireVideo(videoId);
        Long currentFolderId = favoriteMapper.selectActiveFolderId(userId, videoId);
        long targetFolderId;
        if (folderId == null) {
            // 未指定收藏夹时保留已有收藏夹；首次收藏进入默认收藏夹。
            targetFolderId = currentFolderId != null
                    ? currentFolderId
                    : folderService.getDefaultFolderId(userId);
        } else {
            targetFolderId = folderService.requireOwnedFolderId(userId, folderId);
        }
        if (currentFolderId == null || currentFolderId != targetFolderId) {
            favoriteMapper.upsertFavorite(userId, videoId, targetFolderId);
        }
        return new FavoriteStatusVO(true, favoriteMapper.countByVideoId(videoId),
                String.valueOf(targetFolderId));
    }

    @Override
    @Transactional
    public FavoriteStatusVO unfavorite(long videoId, long userId) {
        requireVideo(videoId);
        favoriteMapper.softDeleteFavorite(userId, videoId);
        return new FavoriteStatusVO(false, favoriteMapper.countByVideoId(videoId), null);
    }

    @Override
    @Transactional
    public FavoriteStatusVO moveFavorite(long videoId, long userId, long folderId) {
        requireVideo(videoId);
        Long currentFolderId = favoriteMapper.selectActiveFolderId(userId, videoId);
        if (currentFolderId == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, FAVORITE_NOT_FOUND);
        }
        long targetFolderId = folderService.requireOwnedFolderId(userId, folderId);
        if (currentFolderId != targetFolderId) {
            favoriteMapper.updateFavoriteFolder(userId, videoId, targetFolderId);
        }
        return new FavoriteStatusVO(true, favoriteMapper.countByVideoId(videoId),
                String.valueOf(targetFolderId));
    }

    @Override
    public PageResult<VideoListItemVO> pageFavorites(long userId, int page, int size) {
        long folderId = folderService.getDefaultFolderId(userId);
        Page<Video> result = favoriteMapper.selectFavoriteVideos(new Page<>(page, size), userId, folderId);
        List<VideoListItemVO> list = result.getRecords().stream()
                .map(this::toListItem)
                .toList();
        boolean hasMore = (long) page * size < result.getTotal();
        return new PageResult<>(list, result.getCurrent(), result.getSize(), result.getTotal(), hasMore);
    }

    private void requireVideo(long videoId) {
        Video video = videoMapper.selectById(videoId);
        if (video == null
                || !VideoProcessingStatus.COMPLETED.name().equals(video.getProcessingStatus())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }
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
}
