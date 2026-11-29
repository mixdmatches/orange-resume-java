package com.orange.resume.pojo.vo;

import java.util.List;

/**
 * 会话分页列表返回结构
 */
public record SessionListVO(
        List<SessionVO> list,
        long total,
        int page,
        int pageSize
) {
}
