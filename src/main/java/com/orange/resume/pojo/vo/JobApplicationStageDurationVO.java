package com.orange.resume.pojo.vo;

/**
 * 各阶段平均停留时长（单位：天）
 */
public record JobApplicationStageDurationVO(
        String status,
        String label,
        int sampleCount,
        double avgDays,
        double maxDays) {
}