package com.orange.resume.ai.interview;

import com.orange.resume.ai.interview.model.InterviewFinalResult;
import dev.langchain4j.service.Result;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/**
 * 模拟面试的结构化 AI 服务：生成候选人视角的综合评价报告。
 */
public interface InterviewAiService {

    /**
     * 生成面试最终评价报告（综合得分 + 维度评分 + 成长反馈，结构化输出）。
     *
     * @return 包装了 {@link InterviewFinalResult} 与 token 用量的结果
     */
    @SystemMessage(fromResource = "prompts/interview/final-result-system.txt")
    @UserMessage("面试难度：{{difficulty}}\n\n{{allQaText}}")
    Result<InterviewFinalResult> generateFinal(@V("jobHint") String jobHint,
                                               @V("jdHint") String jdHint,
                                               @V("difficulty") String difficulty,
                                               @V("allQaText") String allQaText);
}
