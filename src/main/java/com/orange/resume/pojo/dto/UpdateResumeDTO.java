package com.orange.resume.pojo.dto;

import jakarta.validation.constraints.NotNull;

import java.util.Map;

/**
 * 更新简历请求参数，title/templateId 可选，content 全量覆盖
 */
public record UpdateResumeDTO(

        String templateId,

        String title,

        @NotNull(message = "简历内容不能为空")
        Map<String, Object> content
) {
}
