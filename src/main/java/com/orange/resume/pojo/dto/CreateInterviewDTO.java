package com.orange.resume.pojo.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 创建面试会话请求
 */
public record CreateInterviewDTO(

        @NotBlank(message = "resumeText 不能为空")
        String resumeText,

        String jobTitle,

        String difficulty,

        String category,

        Integer questionCount,

        String jobDescription,

        String providerId,

        String modelId
) {
}
