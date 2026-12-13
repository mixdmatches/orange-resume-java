package com.orange.resume.pojo.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotBlank;

/** 提交当前题回答的请求体 */
@JsonDeserialize(using = SubmitAnswerDeserializer.class)
public record SubmitAnswerDTO(

        @NotBlank(message = "回答内容不能为空")
        String content
) {
}
