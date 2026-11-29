package com.orange.resume.pojo.vo;

/**
 * 简历列表项摘要，不含 content
 */
public record ResumeSummaryVO(
        String id,
        String title,
        String templateId,
        Long createdAt,
        Long updatedAt
) {
}
