package com.orange.resume.pojo.vo;

import java.util.List;

/**
 * 会话消息游标分页返回结构
 */
public record MessageListVO(
        List<MessageVO> list,
        boolean hasMore,
        String nextCursor
) {
}
