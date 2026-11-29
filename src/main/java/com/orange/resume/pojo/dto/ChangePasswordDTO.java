package com.orange.resume.pojo.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 修改密码请求参数
 */
public record ChangePasswordDTO(

        @NotBlank(message = "旧密码不能为空")
        String oldPassword,

        @NotBlank(message = "新密码不能为空")
        String newPassword
) {
}
