package com.orange.resume.pojo.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 创建 AI 会话请求
 */
public record CreateSessionDTO(

        @NotBlank(message = "resumeId 不能为空")
        String resumeId,

        @NotBlank(message = "type 不能为空")
        String type,

        String title,

        String providerId,

        String modelId
) {
}
