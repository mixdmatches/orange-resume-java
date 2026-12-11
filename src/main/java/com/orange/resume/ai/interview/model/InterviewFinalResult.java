package com.orange.resume.ai.interview.model;

import dev.langchain4j.model.output.structured.Description;

import java.util.List;

/**
 * 面试最终结果的结构化输出：候选人视角的综合评价报告，一次调用生成。
 *
 * <p>面向候选人自测场景，只输出总评：综合得分、维度评分与点评、一段成长反馈。
 * 不做逐题评价（逐题评价的输出 token 随题量线性增长，成本过高），
 * 也不输出录用建议（那是给 HR 的判断，候选人报告不应包含）。
 */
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
