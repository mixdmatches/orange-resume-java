package com.orange.resume.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "langchain4j.open-ai.chat-model")
public record AiModelProperties(String apiKey, String baseUrl, String modelName) {
}
