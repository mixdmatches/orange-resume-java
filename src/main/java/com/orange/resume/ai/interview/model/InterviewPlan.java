package com.orange.resume.ai.interview.model;

import dev.langchain4j.model.output.structured.Description;

import java.util.List;

/**
 * 面试考察计划（大纲）的结构化输出。
 *
 * <p>面试开始时生成一次，作为逐轮出题的硬约束：每轮从计划中挑下一个未覆盖
 * 维度出题，覆盖度写回 {@code covered_dimensions}，使考察范围可评估、可复现。
 */
@Description("整场面试的考察计划（大纲），指导后续逐轮出题的维度与知识点")
public record InterviewPlan(

        @Description("考察维度列表，3 到 6 个，按考察顺序排列，覆盖技术能力、项目深度、技术原理、基础能力、岗位匹配等")
        List<Dimension> dimensions
) {

    /**
     * 计划中的一个考察维度。
     */
    @Description("考察计划中的一个维度")
    public record Dimension(

            @Description("维度名称，简洁唯一，如「项目实现细节」「技术原理」「基础能力」「岗位匹配」")
            String name,

            @Description("该维度下要考察的知识点，2 到 4 个，具体到技术点或项目点")
            List<String> knowledgePoints,

            @Description("该维度目标难度，取值为 easy / medium / hard，需与整场面试难度匹配")
            String difficulty
    ) {
    }
}
