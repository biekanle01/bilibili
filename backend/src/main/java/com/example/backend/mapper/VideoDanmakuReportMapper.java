package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.dto.AdminDanmakuReportRow;
import com.example.backend.entity.VideoDanmakuReport;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * 视频弹幕举报表 Mapper 接口
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
public interface VideoDanmakuReportMapper extends BaseMapper<VideoDanmakuReport> {

    /**
     * 管理员举报列表：联表一次取全，服务端分页。
     */
    List<AdminDanmakuReportRow> selectReportPage(@Param("status") String status,
                                                 @Param("reason") String reason,
                                                 @Param("keyword") String keyword,
                                                 @Param("offset") long offset,
                                                 @Param("limit") int limit);

    /**
     * 管理员举报列表总数，筛选条件与列表一致。
     */
    long countReports(@Param("status") String status,
                      @Param("reason") String reason,
                      @Param("keyword") String keyword);

    /**
     * 管理员举报详情。
     */
    AdminDanmakuReportRow selectReportDetail(@Param("id") long id);

    /**
     * 带状态条件的审核更新：仅 PENDING 可被审核，用于防止并发重复处理。
     *
     * @return 受影响行数，0 表示已被其他管理员审核或记录不存在
     */
    int reviewReport(@Param("id") long id,
                     @Param("status") String status,
                     @Param("reviewerUserId") long reviewerUserId,
                     @Param("reviewNote") String reviewNote,
                     @Param("reviewedAt") LocalDateTime reviewedAt);
}
