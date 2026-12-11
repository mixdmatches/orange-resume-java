package com.orange.resume.ai.interview.model;

import dev.langchain4j.model.output.structured.Description;

import java.util.List;

/**
 * 面试最终结果的结构化输出：综合总结 + 逐题评价，一次调用生成。
 *
 * <p>将原先拆分的「综合总结」与「逐题评价」合并为单次调用，保证两套评分由同一次判断产出，
 * 分数自洽，且无需在总结完成后另行后台逐题评价。
 */
@Description("候选人整场面试的最终结果：综合评分、总结与逐题评价")
public record InterviewFinalResult(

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
        String summaryText,

        @Description("逐题评价，按提问顺序排列，与候选人实际作答的题目一一对应；未作答的题目不要包含")
        List<QuestionEvaluation> evaluations
) {

    /**
     * 单题评价。
     */
    @Description("面试官对候选人某一道题回答的评价")
    public record QuestionEvaluation(

            @Description("该题对应的轮次序号，从 1 开始")
            Integer roundIndex,

            @Description("本题得分，0 到 100 的整数")
            Integer score,

            @Description("回答中的亮点，最多 3 条")
            List<String> strengths,

            @Description("回答中的不足，最多 3 条")
            List<String> weaknesses,

            @Description("综合点评，100-200 字，口语化但专业，不要用分点符号，需引用候选人回答中的原话片段")
            String feedback,

            @Description("改进建议，最多 3 条")
            List<String> suggestions
    ) {
    }
}
