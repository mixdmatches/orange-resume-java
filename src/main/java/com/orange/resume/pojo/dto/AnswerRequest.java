package com.orange.resume.pojo.dto;

import jakarta.validation.constraints.NotBlank;

/** 提交面试回答请求 */
public record AnswerRequest(
        @NotBlank(message = "回答内容不能为空") String content
) {
}
