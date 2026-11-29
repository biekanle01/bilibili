package com.example.backend.service;

import com.example.backend.dto.DanmakuReportQuery;
import com.example.backend.dto.ReviewDanmakuReportRequest;
import com.example.backend.vo.AdminDanmakuReportVO;
import com.example.backend.vo.PageResult;

/**
 * 管理员弹幕举报审核服务。
 */
public interface AdminDanmakuReportService {

    /**
     * 分页查询举报，支持状态、原因与关键词筛选。
     */
    PageResult<AdminDanmakuReportVO> pageReports(DanmakuReportQuery query);

    /**
     * 查询举报详情，不存在时返回 404。
     */
    AdminDanmakuReportVO getReport(long id);

    /**
     * 审核举报：APPROVED 会按已有逻辑删除违规弹幕，REJECTED 保留弹幕。
     *
     * @param reviewerUserId 当前登录管理员 ID，来自 JWT，不接受前端传入
     */
    AdminDanmakuReportVO review(long id, long reviewerUserId, ReviewDanmakuReportRequest request);
}
