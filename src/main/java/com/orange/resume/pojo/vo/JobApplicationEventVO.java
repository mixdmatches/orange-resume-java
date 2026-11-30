package com.orange.resume.pojo.vo;

import java.time.Instant;

/**
 * 投递时间线事件
 */
public record JobApplicationEventVO(
        Long id,
       String fromStatus,
       String fromLabel,
       String toStatus,
       String toLabel,
       String note,
       Instant occurredAt) {
}