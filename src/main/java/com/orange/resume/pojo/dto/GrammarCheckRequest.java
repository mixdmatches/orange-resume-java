package com.orange.resume.pojo.dto;

import jakarta.validation.constraints.NotBlank;

/** 语法纠错请求 */
public record GrammarCheckRequest(
        @NotBlank(message = "简历内容不能为空") String resumeText
) {
}
