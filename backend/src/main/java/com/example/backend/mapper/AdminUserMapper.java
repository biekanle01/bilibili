package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.dto.AdminRecentVideoRow;
import com.example.backend.dto.AdminUserDetailRow;
import com.example.backend.dto.AdminUserRow;
import com.example.backend.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 管理员用户管理数据访问：列表、详情、投稿与封禁状态更新。
 * 归属管理员是否合法由 Spring Security 与 Service 共同保证。
 */
@Mapper
public interface AdminUserMapper extends BaseMapper<User> {

    /**
     * 管理员用户列表总数，筛选条件与列表查询一致。
     */
    long countUsers(@Param("uid") Long uid,
                    @Param("nickname") String nickname,
                    @Param("status") String status);

    /**
     * 管理员用户列表：服务端分页，只查询展示所需字段。
     */
    List<AdminUserRow> selectUserPage(@Param("uid") Long uid,
                                      @Param("nickname") String nickname,
                                      @Param("status") String status,
                                      @Param("oldestFirst") boolean oldestFirst,
                                      @Param("offset") long offset,
                                      @Param("limit") int limit);

    /**
     * 管理员用户详情，联表统计投稿/评论/粉丝/关注与最近封禁信息。
     */
    AdminUserDetailRow selectUserDetail(@Param("id") long id);

    /**
     * 用户最近投稿（未删除），供管理员了解账号情况。
     */
    List<AdminRecentVideoRow> selectRecentVideos(@Param("userId") long userId,
                                                 @Param("limit") int limit);

    /**
     * 带状态条件的封禁更新：仅 ACTIVE 用户可被封禁，用于防止并发重复操作。
     *
     * @return 受影响行数，0 表示用户不存在或已处于封禁状态
     */
    int banUser(@Param("id") long id,
                @Param("reason") String reason,
                @Param("adminUserId") long adminUserId);

    /**
     * 带状态条件的解封更新：仅 BANNED 用户可被解封。
     *
     * @return 受影响行数，0 表示用户不存在或当前未被封禁
     */
    int unbanUser(@Param("id") long id);
}
