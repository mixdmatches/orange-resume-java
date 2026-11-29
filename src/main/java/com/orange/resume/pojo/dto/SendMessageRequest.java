package com.orange.resume.pojo.dto;

import jakarta.validation.constraints.NotBlank;

/** 在会话中发送消息请求 */
public record SendMessageRequest(
        @NotBlank(message = "消息内容不能为空") String content,
        @NotBlank(message = "简历文本不能为空") String resumeText
) {
}
