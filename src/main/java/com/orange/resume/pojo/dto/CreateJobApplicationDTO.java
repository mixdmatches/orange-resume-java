package com.orange.resume.pojo.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 创建投递记录请求参数，appliedAt 为毫秒时间戳，不传则取当前时间
 */
public record CreateJobApplicationDTO(

        String resumeId,

        @NotBlank(message = "公司名称不能为空")
        String company,

        @NotBlank(message = "岗位名称不能为空")
        String jobTitle,

        String jobDescription,

        Long appliedAt,

        String status,

        String note
) {
}