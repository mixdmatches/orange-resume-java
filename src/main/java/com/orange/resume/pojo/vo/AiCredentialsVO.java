package com.orange.resume.pojo.vo;

/**
 * 当前生效的 AI 调用凭证
 */
public record AiCredentialsVO(
        String apiKey,
        String baseUrl,
        String modelId
) {
}
