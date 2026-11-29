package com.orange.resume.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

/**
 * 创建简历请求参数，content 存完整简历对象
 */
public record CreateResumeDTO(

        String id,

        @NotBlank(message = "templateId 不能为空")
        String templateId,

        @NotBlank(message = "简历标题不能为空")
        String title,

        @NotNull(message = "简历内容不能为空")
        Map<String, Object> content
) {
}
