package com.example.backend.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.FavoriteFolderValidation;
import com.example.backend.dto.FavoriteFolderCountRow;
import com.example.backend.entity.UserFavoriteFolder;
import com.example.backend.entity.Video;
import com.example.backend.mapper.UserFavoriteFolderMapper;
import com.example.backend.mapper.VideoFavoriteMapper;
import com.example.backend.service.UserFavoriteFolderService;
import com.example.backend.vo.FavoriteFolderVO;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.VideoListItemVO;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * <p>
 * 用户收藏夹 服务实现类
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
@Service
@RequiredArgsConstructor
public class UserFavoriteFolderServiceImpl extends ServiceImpl<UserFavoriteFolderMapper, UserFavoriteFolder>
        implements UserFavoriteFolderService {

    private static final String FOLDER_NOT_FOUND = "收藏夹不存在";
    private static final String FOLDER_NAME_TAKEN = "收藏夹名称已存在";
    private static final String DEFAULT_FOLDER_DELETE = "默认收藏夹不能删除";
    private static final String DEFAULT_FOLDER_RENAME = "默认收藏夹不能重命名";
    private static final byte DEFAULT_FLAG = 1;

    private final UserFavoriteFolderMapper folderMapper;

    private final VideoFavoriteMapper favoriteMapper;

    @Override
    public List<FavoriteFolderVO> listFolders(long userId) {
        ensureDefaultFolder(userId);
        return folderMapper.selectFoldersWithCount(userId).stream()
                .map(this::toVO)
                .toList();
    }

    @Override
    @Transactional
    public FavoriteFolderVO createFolder(long userId, String name) {
        ensureDefaultFolder(userId);
        String displayName = FavoriteFolderValidation.requireValidName(name);
        UserFavoriteFolder folder = new UserFavoriteFolder();
        folder.setUserId(userId);
        folder.setName(displayName);
        folder.setNameNormalized(FavoriteFolderValidation.normalize(displayName));
        folder.setIsDefault((byte) 0);
        try {
            folderMapper.insert(folder);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(ErrorCode.CONFLICT, FOLDER_NAME_TAKEN);
        }
        UserFavoriteFolder saved = folderMapper.selectById(folder.getId());
        return toVO(saved == null ? folder : saved, 0L);
    }

    @Override
    public FavoriteFolderVO getFolder(long userId, long folderId) {
        UserFavoriteFolder folder = requireOwnedFolder(userId, folderId);
        return toVO(folder, folderMapper.countVisibleVideos(userId, folderId));
    }

    @Override
    @Transactional
    public FavoriteFolderVO renameFolder(long userId, long folderId, String name) {
        UserFavoriteFolder folder = requireOwnedFolder(userId, folderId);
        if (isDefault(folder)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, DEFAULT_FOLDER_RENAME);
        }
        String displayName = FavoriteFolderValidation.requireValidName(name);
        UserFavoriteFolder update = new UserFavoriteFolder();
        update.setId(folderId);
        update.setName(displayName);
        update.setNameNormalized(FavoriteFolderValidation.normalize(displayName));
        try {
            folderMapper.updateById(update);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(ErrorCode.CONFLICT, FOLDER_NAME_TAKEN);
        }
        UserFavoriteFolder saved = folderMapper.selectById(folderId);
        return toVO(saved == null ? update : saved, folderMapper.countVisibleVideos(userId, folderId));
    }

    @Override
    @Transactional
    public void deleteFolder(long userId, long folderId) {
        UserFavoriteFolder folder = requireOwnedFolder(userId, folderId);
        if (isDefault(folder)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, DEFAULT_FOLDER_DELETE);
        }
        long defaultFolderId = ensureDefaultFolder(userId);
        favoriteMapper.moveFavoritesToFolder(userId, folderId, defaultFolderId);
        folderMapper.deleteById(folderId);
    }

    @Override
    public PageResult<VideoListItemVO> pageFolderVideos(long userId, long folderId, int page, int size) {
        requireOwnedFolderId(userId, folderId);
        Page<Video> result = favoriteMapper.selectFavoriteVideos(new Page<>(page, size), userId, folderId);
        List<VideoListItemVO> list = result.getRecords().stream()
                .map(this::toListItem)
                .toList();
        boolean hasMore = (long) page * size < result.getTotal();
        return new PageResult<>(list, result.getCurrent(), result.getSize(), result.getTotal(), hasMore);
    }

    @Override
    public long ensureDefaultFolder(long userId) {
        String normalized = FavoriteFolderValidation.normalize(FavoriteFolderValidation.DEFAULT_FOLDER_NAME);
        folderMapper.insertDefaultIgnore(userId, FavoriteFolderValidation.DEFAULT_FOLDER_NAME, normalized);
        UserFavoriteFolder folder = folderMapper.selectOne(Wrappers.<UserFavoriteFolder>lambdaQuery()
                .eq(UserFavoriteFolder::getUserId, userId)
                .eq(UserFavoriteFolder::getIsDefault, DEFAULT_FLAG)
                .last("LIMIT 1"));
        if (folder == null) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "默认收藏夹初始化失败");
        }
        return folder.getId();
    }

    @Override
    public long getDefaultFolderId(long userId) {
        return ensureDefaultFolder(userId);
    }

    @Override
    public long requireOwnedFolderId(long userId, long folderId) {
        return requireOwnedFolder(userId, folderId).getId();
    }

    private UserFavoriteFolder requireOwnedFolder(long userId, long folderId) {
        UserFavoriteFolder folder = folderMapper.selectById(folderId);
        if (folder == null || !Long.valueOf(userId).equals(folder.getUserId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, FOLDER_NOT_FOUND);
        }
        return folder;
    }

    private boolean isDefault(UserFavoriteFolder folder) {
        return folder.getIsDefault() != null && folder.getIsDefault() == DEFAULT_FLAG;
    }

    private FavoriteFolderVO toVO(FavoriteFolderCountRow row) {
        return new FavoriteFolderVO(
                String.valueOf(row.getId()),
                row.getName(),
                row.getIsDefault() != null && row.getIsDefault() == DEFAULT_FLAG,
                row.getVideoCount() == null ? 0L : row.getVideoCount(),
                row.getCreatedAt(),
                row.getUpdatedAt());
    }

    private FavoriteFolderVO toVO(UserFavoriteFolder folder, long videoCount) {
        return new FavoriteFolderVO(
                String.valueOf(folder.getId()),
                folder.getName(),
                isDefault(folder),
                videoCount,
                folder.getCreatedAt(),
                folder.getUpdatedAt());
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
