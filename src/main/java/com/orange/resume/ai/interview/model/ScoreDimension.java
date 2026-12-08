package com.orange.resume.ai.interview.model;

import dev.langchain4j.model.output.structured.Description;

/**
 * 总结评分中的单个维度。
 */
@Description("面试评分的一个维度")
public record ScoreDimension(

        @Description("维度名称，取值为：技术能力 / 项目深度 / 沟通表达 / 问题解决")
        String name,

        @Description("该维度得分，0 到 100 的整数")
        Integer score,

        @Description("该维度点评，20-50 字")
        String comment
) {
}
