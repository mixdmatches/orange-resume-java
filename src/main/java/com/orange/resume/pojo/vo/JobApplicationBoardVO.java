package com.orange.resume.pojo.vo;

import java.util.List;

/**
 * 看板视图：按状态分列，附带总览统计
 */
public record JobApplicationBoardVO(
        List<JobApplicationBoardColumnVO> columns,
        int total,
        int activeCount,
        int staleCount) {
}