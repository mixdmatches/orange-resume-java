package com.orange.resume.pojo.vo;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 面试列表项
 */
public record InterviewListItemVO(
        String id,
        String title,
        String difficulty,
        String jobTitle,
        String currentStep,
        Integer currentRound,
        Integer totalRounds,
        BigDecimal totalScore,
        Instant createdAt,
        Instant updatedAt
) {
}
