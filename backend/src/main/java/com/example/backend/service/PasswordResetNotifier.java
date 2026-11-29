package com.example.backend.service;

import java.time.LocalDateTime;

/**
 * 密码重置凭证发送渠道抽象。真实邮件 / 短信 / 站内信服务应实现本接口，
 * 通过配置与依赖注入替换默认实现；业务代码不绑定任何第三方平台。
 */
public interface PasswordResetNotifier {

    /**
     * 当前是否配置了真实可用的发送渠道。
     */
    boolean isDeliveryAvailable();

    /**
     * 发送一次性重置凭证。实现方不得记录明文 token 日志。
     */
    void send(PasswordResetMessage message);
}
