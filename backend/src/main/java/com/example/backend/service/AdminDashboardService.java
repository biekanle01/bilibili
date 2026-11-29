package com.example.backend.service;

import com.example.backend.vo.AdminDashboardVO;

/**
 * 管理首页概览服务。
 */
public interface AdminDashboardService {

    /**
     * 获取全站统计与最近注册用户、最近投稿视频。
     */
    AdminDashboardVO getOverview();
}
