package com.orange.resume.pojo.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 登录请求参数，usernameOrEmail 支持用户名或邮箱
 */
public record LoginDTO(

        @NotBlank(message = "用户名或邮箱不能为空")
        String usernameOrEmail,

        @NotBlank(message = "密码不能为空")
        String password
) {
}
