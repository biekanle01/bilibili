package com.example.backend.security;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * 密码编码配置。
 */
@Data
@Validated
@ConfigurationProperties(prefix = "app.security")
public class SecurityProperties {

    @Min(value = 4, message = "BCrypt 成本因子不得小于 4")
    @Max(value = 31, message = "BCrypt 成本因子不得大于 31")
    private int bcryptStrength = 10;
}
