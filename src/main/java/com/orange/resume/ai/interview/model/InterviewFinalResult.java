package com.orange.resume.ai.interview.model;

import dev.langchain4j.model.output.structured.Description;

import java.util.List;

/** 面试最终结果的结构化输出：候选人视角的综合评价报告，一次调用生成 */
@Description("候选人整场面试的最终评价报告：综合得分、维度评分与成长反馈")
public record InterviewFinalResult(

        @Description("综合得分，0 到 100 的整数")
        Integer overallScore,

        @Description("固定 4 个评分维度：技术能力 / 项目深度 / 沟通表达 / 问题解决")
        List<ScoreDimension> dimensions,

        @Description("Markdown 格式的成长反馈，200-400 字，面向候选人，聚焦哪里做得好、哪里可提升、建议如何补足")
        String summaryText
) {
}
