package com.orange.resume.pojo.vo;

/** 单个评分维度 */
public record ScoreDimensionVO(
        String name,
        Integer score,
        String comment
) {
}
