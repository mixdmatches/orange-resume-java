package com.orange.resume.ai.interview.model;

import dev.langchain4j.model.output.structured.Description;

import java.util.List;

/**
 * 单题评价的结构化输出
 */
@Description("面试官对候选人单题回答的评价")
public record AnswerEvaluation(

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
