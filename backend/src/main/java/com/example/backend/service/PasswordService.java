package com.example.backend.service;

import com.example.backend.dto.ChangePasswordRequest;
import com.example.backend.dto.PasswordResetConfirmRequest;
import com.example.backend.dto.PasswordResetRequest;
import com.example.backend.security.ClientInfo;
import com.example.backend.vo.PasswordResetRequestVO;

/**
 * 密码修改与找回。
 */
public interface PasswordService {

    /**
     * 已登录用户修改密码：校验当前密码，成功后撤销全部旧会话并重建当前设备会话。
     */
    AuthSessionResult changePassword(long userId, ClientInfo client, ChangePasswordRequest request);

    /**
     * 发起密码找回：无论账号是否存在都返回一致结果，避免账号枚举。
     */
    PasswordResetRequestVO requestReset(PasswordResetRequest request, String ipAddress);

    /**
     * 使用一次性凭证重置密码；成功后使全部会话失效。
     */
    void confirmReset(PasswordResetConfirmRequest request, String ipAddress);
}
