package com.orange.resume.pojo.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * 重置密码请求参数
 */
public record ResetPasswordDTO(

        @NotBlank(message = "邮箱不能为空")
        @Email(message = "邮箱格式错误")
        String email,

        @NotBlank(message = "验证码不能为空")
        String code,

        @NotBlank(message = "新密码不能为空")
        String newPassword
) {
}
