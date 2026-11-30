package com.orange.resume.pojo.vo;

import java.util.List;

/**
 * 投递统计面板
 */
public record JobApplicationStatsVO(
        int total,
        int activeCount,
        int interviewCount,
        int offerCount,
        int rejectedCount,
        int noResponseCount,
        double interviewRate,
        double offerRate,
        Double avgResponseDays,
        List<JobApplicationStatusCountVO> statusCounts,
        List<JobApplicationStageDurationVO> stageDurations) {
}