package com.orange.resume.pojo.dto;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;

/**
 * 提交回答 body 反序列化：同时接受裸字符串与 { content: "..." } 对象
 *
 * <p>原先 Controller 直接用 {@code @RequestBody String}，配合 application/json 时
 * Spring 的 StringHttpMessageConverter 会把整个请求体原文当字符串收下，
 * 导致 {@code {"content":"xxx"}} 被整体写入 content 列。
 */
public class SubmitAnswerDeserializer extends JsonDeserializer<SubmitAnswerDTO> {

    @Override
    public SubmitAnswerDTO deserialize(JsonParser parser, DeserializationContext ctxt) throws IOException {
        JsonNode node = parser.getCodec().readTree(parser);
        String content = null;
        if (node.isTextual()) {
            // 裸字符串： "我的回答"
            content = node.asText();
        } else if (node.isObject()) {
            // 对象包裹： { "content": "我的回答" }
            JsonNode field = node.get("content");
            if (field != null && !field.isNull()) {
                content = field.asText();
            }
        }
        return new SubmitAnswerDTO(content);
    }
}
