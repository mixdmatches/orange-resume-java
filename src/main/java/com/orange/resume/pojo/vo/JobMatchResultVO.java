package com.orange.resume.pojo.vo;

import java.util.List;

/** 简历与 JD 匹配度分析结果 */
public record JobMatchResultVO(
        Integer matchScore,
        List<String> matchedSkills,
        List<String> missingSkills,
        List<JobMatchPointVO> highlights,
        List<JobMatchPointVO> weaknesses,
        List<String> suggestions
) {
}
