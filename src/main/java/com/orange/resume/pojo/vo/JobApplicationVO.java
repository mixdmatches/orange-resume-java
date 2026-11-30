package com.orange.resume.pojo.vo;

import java.time.Instant;

/**
 * 投递记录卡片，看板列与列表共用
 */
public record JobApplicationVO(
        Long id,
        String resumeId,
        String resumeTitle,
        String company,
        String jobTitle,
        String jobDescription,
        String status,
        String statusLabel,
        Instant appliedAt,
        Instant statusChangedAt,
        Integer daysSinceApplied,
        Integer daysInStatus,
        boolean stale,
        String reminder,
        String note,
        Instant createdAt,
        Instant updatedAt
) {
}