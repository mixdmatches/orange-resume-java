package com.orange.resume.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * AI 相关配置，对应 application.yml 中的 orange.ai
 */
@ConfigurationProperties(prefix = "orange.ai")
public record AiProperties(String encryptionKey) {
}
