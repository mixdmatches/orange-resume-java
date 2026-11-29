package com.orange.resume.pojo.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;

import java.util.List;

/**
 * 批量删除简历请求，兼容两种 body：
 * 1) 纯数组 ["id1","id2"]（前端 axios { data: ids } 实际发送）
 * 2) 对象 { ids: ["id1","id2"] }（后端 DTO 文档约定）
 */
@JsonDeserialize(using = DeleteBatchResumeDeserializer.class)
public record DeleteBatchResumeDTO(List<String> ids) {

    public DeleteBatchResumeDTO {
        ids = ids == null ? List.of() : ids;
    }
}
