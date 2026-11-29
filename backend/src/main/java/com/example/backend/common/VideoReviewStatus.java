package com.example.backend.common;

/**
 * 视频审核状态，与用户删除、管理员下架、处理失败保持独立。
 */
public enum VideoReviewStatus {
    PENDING,
    APPROVED,
    REJECTED
}
