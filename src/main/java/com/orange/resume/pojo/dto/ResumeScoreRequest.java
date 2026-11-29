package com.orange.resume.pojo.dto;

import jakarta.validation.constraints.NotBlank;

/** 简历质量评分请求 */
public record ResumeScoreRequest(
        @NotBlank(message = "简历内容不能为空") String resumeText
) {
}
