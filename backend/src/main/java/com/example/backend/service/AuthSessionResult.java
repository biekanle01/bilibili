package com.example.backend.service;

import com.example.backend.vo.AuthTokenVO;
import com.example.backend.vo.UserVO;

import java.time.LocalDateTime;

/**
 * 登录 / 刷新结果：包含 Access Token 响应体与需要写入 HttpOnly Cookie 的 Refresh Token 明文。
 * 该类仅在服务端内部流转，禁止序列化返回给客户端。
 */
public record AuthSessionResult(AuthTokenVO tokens, String refreshToken, LocalDateTime refreshExpiresAt) {

    public String token() {
        return tokens.token();
    }

    public long expiresIn() {
        return tokens.expiresIn();
    }

    public UserVO user() {
        return tokens.user();
    }
}
