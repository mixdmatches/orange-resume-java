package com.orange.resume.pojo.dto;

import jakarta.validation.constraints.NotBlank;

/** 简历与 JD 匹配度分析请求 */
public record JobMatchRequest(
        @NotBlank(message = "简历内容不能为空") String resumeText,
        @NotBlank(message = "岗位描述不能为空") String jobDescription
) {
}
