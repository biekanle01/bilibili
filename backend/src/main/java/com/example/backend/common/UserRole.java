package com.example.backend.common;

/**
 * 用户角色：普通用户、平台管理员与超级管理员。
 * 超级管理员同时具备管理员权限，可访问管理员专属的最高权限接口。
 */
public enum UserRole {
    USER,
    ADMIN,
    SUPER_ADMIN
}
