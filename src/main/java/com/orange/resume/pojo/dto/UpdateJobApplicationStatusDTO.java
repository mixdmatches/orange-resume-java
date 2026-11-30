package com.orange.resume.pojo.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 变更投递状态请求参数，用于看板拖拽或手动流转
 */
public record UpdateJobApplicationStatusDTO(
        @NotBlank(message = "目标状态不能为空")
        String status,
        String note
) {
}