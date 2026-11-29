package com.orange.resume.pojo.dto;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * 批量删除 body 反序列化：同时接受数组与 { ids: [...] } 对象
 */
public class DeleteBatchResumeDeserializer extends JsonDeserializer<DeleteBatchResumeDTO> {

    @Override
    public DeleteBatchResumeDTO deserialize(JsonParser parser, DeserializationContext ctxt) throws IOException {
        JsonNode node = parser.getCodec().readTree(parser);
        JsonNode array = node.isArray() ? node : (node.isObject() ? node.get("ids") : null);
        List<String> ids = new ArrayList<>();
        if (array != null && array.isArray()) {
            for (JsonNode item : array) {
                ids.add(item.asText());
            }
        }
        return new DeleteBatchResumeDTO(ids);
    }
}
