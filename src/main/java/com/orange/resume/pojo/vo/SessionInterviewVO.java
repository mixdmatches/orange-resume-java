package com.orange.resume.pojo.vo;

import java.math.BigDecimal;

/**
 * 会话内嵌的面试扩展信息
 */
public record SessionInterviewVO(
        String resumeText,
        String jobTitle,
        String difficulty,
        String category,
        BigDecimal totalScore,
        String summary,
        Integer durationSec
) {
}
