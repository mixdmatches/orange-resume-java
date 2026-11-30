package com.orange.resume.pojo.vo;

import java.util.List;

/**
 * 看板单列：一个状态一列
 */
public record JobApplicationBoardColumnVO(
        String status,
        String label,
        int stageOrder,
        List<JobApplicationVO> items) {
}