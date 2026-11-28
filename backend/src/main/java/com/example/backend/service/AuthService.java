package com.example.backend.service;

import com.example.backend.dto.LoginRequest;
import com.example.backend.dto.RegisterRequest;
import com.example.backend.vo.AuthTokenVO;
import com.example.backend.vo.UserVO;

/**
 * 账号认证业务。
 */
public interface AuthService {

    AuthTokenVO register(RegisterRequest request);

    AuthTokenVO login(LoginRequest request);

    UserVO currentUser(long userId);
}
