package com.example.backend.security;

/**
 * 客户端设备描述信息。仅用于展示，设备身份以服务端 sessionId 为准。
 */
public record ClientInfo(
        String deviceName,
        String os,
        String browser,
        String ipAddress,
        String userAgent) {

    public static ClientInfo unknown() {
        return new ClientInfo("未知设备", null, null, null, null);
    }
}
