package com.orange.resume.pojo.vo;

import java.util.List;

/**
 * 面试分页列表返回结构（字段名为 items，与 Node 对齐）
 */
public record InterviewListVO(
        List<InterviewListItemVO> items,
        long total,
        int page,
        int pageSize
) {
}
