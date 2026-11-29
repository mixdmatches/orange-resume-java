package com.orange.resume.pojo.vo;

import java.util.List;

/** 简历评分结果 */
public record ResumeScoreResultVO(
        Integer totalScore,
        String grade,
        List<ScoreDimensionVO> dimensions,
        String overallComment,
        List<String> top3Issues,
        List<String> top3Highlights
) {
}
