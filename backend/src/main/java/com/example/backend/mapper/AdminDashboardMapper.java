package com.example.backend.mapper;

import com.example.backend.dto.AdminDashboardStatisticsRow;
import com.example.backend.dto.AdminRecentUserRow;
import com.example.backend.dto.AdminRecentVideoRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理首页只读查询，统计与最近动态均使用聚合/联表查询。
 */
@Mapper
public interface AdminDashboardMapper {

    /**
     * 一次聚合查询返回全站总量与今日新增量，避免多次往返数据库。
     *
     * @param todayStart    今日开始时间（含）
     * @param tomorrowStart 明日开始时间（不含）
     */
    AdminDashboardStatisticsRow selectStatistics(@Param("todayStart") LocalDateTime todayStart,
                                                 @Param("tomorrowStart") LocalDateTime tomorrowStart);

    /**
     * 最近注册用户，按注册时间倒序。
     */
    List<AdminRecentUserRow> selectRecentUsers(@Param("limit") int limit);

    /**
     * 最近投稿视频（含处理中），联表带出投稿人昵称。
     */
    List<AdminRecentVideoRow> selectRecentVideos(@Param("limit") int limit);
}
