package com.example.backend.security;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 密码重置安全配置。
 */
@Data
@ConfigurationProperties(prefix = "app.password-reset")
public class PasswordResetProperties {

    private long tokenTtlSeconds = 1800;

    private long requestWindowSeconds = 3600;

    private int maxRequestsPerUserPerWindow = 5;

    private int maxRequestsPerIpPerWindow = 10;

    private long confirmWindowSeconds = 900;

    private int maxConfirmAttemptsPerIp = 20;

    /**
     * 是否已接入真实发送渠道。默认 false：只生成凭证并交由通知抽象处理，
     * 接口会明确返回 deliveryAvailable=false，不会伪造成发送成功。
     */
    private boolean deliveryEnabled = false;
}
