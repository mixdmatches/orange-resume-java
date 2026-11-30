package com.orange.resume.pojo.vo;

import java.util.List;

/**
 * 投递详情：基础信息 + 状态时间线
 */
public record JobApplicationDetailVO(
        JobApplicationVO application,
        List<JobApplicationEventVO> timeline) {
}