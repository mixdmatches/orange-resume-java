package com.orange.resume.pojo.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 刷新令牌请求参数
 */
public record RefreshTokenDTO(

        @NotBlank(message = "refreshToken 不能为空")
        String refreshToken
) {
}
