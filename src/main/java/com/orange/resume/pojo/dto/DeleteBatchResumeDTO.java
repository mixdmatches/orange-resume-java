package com.orange.resume.pojo.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;

import java.util.List;

/** 批量删除简历请求，兼容两种 body： */
@JsonDeserialize(using = DeleteBatchResumeDeserializer.class)
public record DeleteBatchResumeDTO(List<String> ids) {

    public DeleteBatchResumeDTO {
        ids = ids == null ? List.of() : ids;
    }
}
