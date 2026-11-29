package com.orange.resume.pojo.vo;

/**
 * 脱敏后的服务商配置（apiKeyCipher 为解密后的明文）
 */
public record MaskedProviderVO(
        String providerId,
        String providerName,
        String apiKeyCipher,
        String modelId,
        String apiEndpoint
) {
}
