package com.orange.resume.pojo.vo;

import java.time.Instant;

/**
 * 会话消息返回结构
 */
public record MessageVO(
        String id,
        String sessionId,
        String role,
        String kind,
        String content,
        Integer promptTokens,
        Integer completionTokens,
        Object toolCalls,
        String streamStatus,
        String errorMessage,
        Instant createdAt
) {
}
