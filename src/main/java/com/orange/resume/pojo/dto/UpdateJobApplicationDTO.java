package com.orange.resume.pojo.dto;

/**
 * 更新投递记录请求参数
 */
public record UpdateJobApplicationDTO(
        String resumeId,
        String company,
        String jobTitle,
        String jobDescription,
        Long appliedAt,
        String note
) {
}