package com.example.backend.service.impl;

import com.example.backend.security.PasswordResetProperties;
import com.example.backend.service.PasswordResetMessage;
import com.example.backend.service.PasswordResetNotifier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 默认密码重置通知实现：不伪造发送成功。
 *
 * <p>项目当前没有邮件 / 短信基础设施，因此这里只安全地接收凭证并记录“未配置渠道”。
 * 若部署方接入真实渠道，可提供同类型的 {@link PasswordResetNotifier} 实现并替换本 Bean。
 * 日志中绝不输出明文 token。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DefaultPasswordResetNotifier implements PasswordResetNotifier {

    private final PasswordResetProperties properties;

    @Override
    public boolean isDeliveryAvailable() {
        // 仅有开关不足以证明渠道可用；默认实现始终报告不可用，避免误导用户。
        if (properties.isDeliveryEnabled()) {
            log.warn("app.password-reset.delivery-enabled 已开启，但尚未接入真实发送渠道实现");
        }
        return false;
    }

    @Override
    public void send(PasswordResetMessage message) {
        log.info("已生成密码重置凭证，但未配置发送渠道：userId={}, expiresAt={}",
                message.userId(), message.expiresAt());
    }
}
