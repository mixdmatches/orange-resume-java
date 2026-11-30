package com.orange.resume.pojo.vo;

/**
 * 各状态投递数量
 */
public record JobApplicationStatusCountVO(
        String status,
        String label,
        int count
) {
}