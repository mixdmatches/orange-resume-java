package com.orange.resume.pojo.vo;

import java.time.Instant;

/**
 * 会话返回结构
 */
public record SessionVO(
        String id,
        String resumeId,
        Integer userId,
        String type,
        String title,
        String providerId,
        String modelId,
        String status,
        Integer messageCount,
        SessionInterviewVO interviewSession,
        Instant createdAt,
        Instant updatedAt
) {
}
