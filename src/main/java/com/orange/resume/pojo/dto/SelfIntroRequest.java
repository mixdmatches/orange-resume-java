package com.orange.resume.pojo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** 自我介绍生成请求 */
public record SelfIntroRequest(
        @NotBlank(message = "简历内容不能为空") String resumeText,
        @NotNull(message = "生成选项不能为空") SelfIntroOptions options
) {
}
