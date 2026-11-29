package com.example.backend.vo;

/**
 * 密码找回请求结果：仅告知当前系统是否配置了可用的发送渠道，不透露账号是否存在。
 */
public record PasswordResetRequestVO(boolean deliveryAvailable) {
}
