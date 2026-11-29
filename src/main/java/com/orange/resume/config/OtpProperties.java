package com.orange.resume.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 邮箱验证码配置，对应 application.yml 中的 orange.otp
 */
@ConfigurationProperties(prefix = "orange.otp")
public record OtpProperties(
        String hmacSecret,
        long codeTtlSeconds,
        long resendCooldownSeconds,
        int maxAttempts
) {
}
