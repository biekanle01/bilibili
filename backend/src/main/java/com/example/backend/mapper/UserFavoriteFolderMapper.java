package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.dto.FavoriteFolderCountRow;
import com.example.backend.entity.UserFavoriteFolder;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * <p>
 * 用户收藏夹 Mapper 接口
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
public interface UserFavoriteFolderMapper extends BaseMapper<UserFavoriteFolder> {

    /**
     * 幂等创建默认收藏夹：已存在时忽略唯一键冲突。
     */
    int insertDefaultIgnore(@Param("userId") long userId,
                            @Param("name") String name,
                            @Param("nameNormalized") String nameNormalized);

    /**
     * 查询用户收藏夹列表，并统计每个收藏夹内可见视频数量。
     */
    List<FavoriteFolderCountRow> selectFoldersWithCount(@Param("userId") long userId);

    /**
     * 统计收藏夹内可见视频数量。
     */
    long countVisibleVideos(@Param("userId") long userId, @Param("folderId") long folderId);
}
