package com.orange.resume.pojo.dto;

import jakarta.validation.constraints.NotBlank;

/** 测试 AI 服务商连接请求 */
public record TestConnectionRequest(
        @NotBlank(message = "providerId 不能为空") String providerId
) {
}
