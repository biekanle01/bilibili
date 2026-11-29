package com.example.backend.service;

import com.example.backend.dto.LoginRequest;
import com.example.backend.dto.RegisterRequest;
import com.example.backend.security.ClientInfo;
import com.example.backend.vo.UserVO;

/**
 * 账号认证业务。
 */
public interface AuthService {

    AuthSessionResult register(RegisterRequest request, ClientInfo client);

    AuthSessionResult login(LoginRequest request, ClientInfo client);

    /**
     * 使用 Refresh Token 轮换并签发新的 Access Token。
     */
    AuthSessionResult refresh(String refreshToken);

    /**
     * 登出：撤销当前 Access Token（黑名单）与会话。
     */
    void logout(String accessToken, String refreshToken);

    UserVO currentUser(long userId);
}
