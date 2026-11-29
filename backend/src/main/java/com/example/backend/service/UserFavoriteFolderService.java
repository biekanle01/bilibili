package com.example.backend.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.example.backend.entity.UserFavoriteFolder;
import com.example.backend.vo.FavoriteFolderVO;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.VideoListItemVO;

import java.util.List;

/**
 * <p>
 * 用户收藏夹 服务类
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
public interface UserFavoriteFolderService extends IService<UserFavoriteFolder> {

    /**
     * 查询当前用户的收藏夹列表，默认收藏夹排在最前。
     */
    List<FavoriteFolderVO> listFolders(long userId);

    /**
     * 创建普通收藏夹，同一用户下名称不允许重复。
     */
    FavoriteFolderVO createFolder(long userId, String name);

    /**
     * 查询收藏夹详情；不存在或不属于当前用户时返回 404。
     */
    FavoriteFolderVO getFolder(long userId, long folderId);

    /**
     * 重命名普通收藏夹；默认收藏夹不允许重命名。
     */
    FavoriteFolderVO renameFolder(long userId, long folderId, String name);

    /**
     * 删除普通收藏夹，并把其中的有效收藏迁移到默认收藏夹。
     */
    void deleteFolder(long userId, long folderId);

    /**
     * 分页查询指定收藏夹内的可见视频。
     */
    PageResult<VideoListItemVO> pageFolderVideos(long userId, long folderId, int page, int size);

    /**
     * 确保用户拥有默认收藏夹，返回默认收藏夹 ID。
     */
    long ensureDefaultFolder(long userId);

    /**
     * 获取默认收藏夹 ID，不存在时创建。
     */
    long getDefaultFolderId(long userId);

    /**
     * 校验收藏夹归属于当前用户并返回 ID；不存在或越权返回 404。
     */
    long requireOwnedFolderId(long userId, long folderId);
}
