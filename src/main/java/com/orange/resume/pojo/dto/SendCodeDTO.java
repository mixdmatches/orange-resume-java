package com.orange.resume.pojo.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * 发送邮箱验证码请求参数
 */
public record SendCodeDTO(

        @NotBlank(message = "邮箱不能为空")
        @Email(message = "邮箱格式错误")
        String email
) {
}
