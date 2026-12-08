package com.orange.resume.pojo.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotBlank;

/**
 * 提交当前题回答的请求体
 *
 * <p>兼容两种前端写法：
 * <ul>
 *   <li>裸 JSON 字符串：{@code "我的回答"}</li>
 *   <li>对象包裹：{@code {"content": "我的回答"}}</li>
 * </ul>
 * 由 {@link SubmitAnswerDeserializer} 统一解析为纯文本，避免把整个 JSON 原文落库。
 */
@JsonDeserialize(using = SubmitAnswerDeserializer.class)
public record SubmitAnswerDTO(

        @NotBlank(message = "回答内容不能为空")
        String content
) {
}
