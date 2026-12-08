package com.orange.resume.ai.interview.model;

import dev.langchain4j.model.output.structured.Description;

import java.util.List;

/**
 * 综合总结评分的结构化输出
 */
@Description("候选人整场面试的综合评分与总结")
public record InterviewSummaryResult(

        @Description("综合得分，0 到 100 的整数")
        Integer overallScore,

        @Description("固定 4 个评分维度：技术能力 / 项目深度 / 沟通表达 / 问题解决")
        List<ScoreDimension> dimensions,

        @Description("优势亮点，3 条")
        List<String> strengths,

        @Description("待改进点，3 条")
        List<String> weaknesses,

        @Description("改进建议，3 条")
        List<String> suggestions,

        @Description("最终结论，取值为：强烈推荐 / 推荐 / 考虑 / 暂不推荐")
        String finalVerdict,

        @Description("Markdown 格式的面试总结，200-400 字，包含整体印象、优势亮点、待改进点、最终结论四段")
        String summaryText
) {
}
