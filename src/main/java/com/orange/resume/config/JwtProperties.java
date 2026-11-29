package com.orange.resume.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT 配置，对应 application.yml 中的 orange.jwt
 */
@ConfigurationProperties(prefix = "orange.jwt")
public record JwtProperties(
        String secret,
        long accessExpiresSeconds,
        long refreshExpiresSeconds
) {
}
