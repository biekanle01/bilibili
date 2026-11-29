package com.example.backend.common;

/**
 * 视频管理员可见状态：HIDDEN 表示被管理员违规下架，不代表用户删除或处理失败。
 */
public enum VideoVisibilityStatus {
    VISIBLE,
    HIDDEN
}
