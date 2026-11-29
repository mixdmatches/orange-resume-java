package com.orange.resume.pojo.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 新增/更新 AI 服务商配置请求（apiKeyEnc 实为明文 API Key，与 Node 字段命名保持一致）
 */
public record CreateAiConfigDTO(

        String providerId,

        @NotBlank(message = "服务商名不能为空")
        String providerName,

        @NotBlank(message = "API Key 不能为空")
        String apiKeyEnc,

        @NotBlank(message = "模型 ID 不能为空")
        String modelId,

        @NotBlank(message = "API 地址不能为空")
        String apiEndpoint
) {
}
