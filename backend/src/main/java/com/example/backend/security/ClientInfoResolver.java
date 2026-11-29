package com.example.backend.security;

import jakarta.servlet.http.HttpServletRequest;

import java.util.Locale;

/**
 * 从请求头解析设备描述。User-Agent 可伪造，因此只作为展示信息，不用于可信设备身份判定。
 */
public final class ClientInfoResolver {

    private ClientInfoResolver() {
    }

    public static ClientInfo resolve(HttpServletRequest request) {
        if (request == null) {
            return ClientInfo.unknown();
        }
        String userAgent = truncate(request.getHeader("User-Agent"), 512);
        String os = detectOs(userAgent);
        String browser = detectBrowser(userAgent);
        String deviceName = buildDeviceName(os, browser);
        return new ClientInfo(deviceName, os, browser, resolveIp(request), userAgent);
    }

    private static String detectOs(String userAgent) {
        if (userAgent == null) {
            return null;
        }
        String ua = userAgent.toLowerCase(Locale.ROOT);
        if (ua.contains("windows")) {
            return "Windows";
        }
        if (ua.contains("android")) {
            return "Android";
        }
        if (ua.contains("iphone") || ua.contains("ipad") || ua.contains("ios")) {
            return "iOS";
        }
        if (ua.contains("mac os") || ua.contains("macintosh")) {
            return "macOS";
        }
        if (ua.contains("linux")) {
            return "Linux";
        }
        return "未知系统";
    }

    private static String detectBrowser(String userAgent) {
        if (userAgent == null) {
            return null;
        }
        String ua = userAgent.toLowerCase(Locale.ROOT);
        if (ua.contains("edg/")) {
            return "Edge";
        }
        if (ua.contains("opr/") || ua.contains("opera")) {
            return "Opera";
        }
        if (ua.contains("firefox/")) {
            return "Firefox";
        }
        if (ua.contains("chrome/") || ua.contains("crios/")) {
            return "Chrome";
        }
        if (ua.contains("safari/")) {
            return "Safari";
        }
        return "未知浏览器";
    }

    private static String buildDeviceName(String os, String browser) {
        if (os == null && browser == null) {
            return "未知设备";
        }
        return (browser == null ? "未知浏览器" : browser) + " · " + (os == null ? "未知系统" : os);
    }

    private static String resolveIp(HttpServletRequest request) {
        // 仅信任容器/反向代理注入的首个转发地址；生产需确保代理正确覆盖该头，避免伪造。
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            int comma = forwarded.indexOf(',');
            String first = comma >= 0 ? forwarded.substring(0, comma) : forwarded;
            return truncate(first.trim(), 64);
        }
        return truncate(request.getRemoteAddr(), 64);
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
