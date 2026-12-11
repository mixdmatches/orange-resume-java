package com.orange.resume.ai.interview;

import com.orange.resume.ai.interview.model.InterviewPlan;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/**
 * 面试考察计划（大纲）的生成服务。
 *
 * <p>单次调用、不挂对话记忆。返回 {@link Response} 以便上层读取 token 用量。
 */
public interface InterviewPlanAiService {

    /**
     * 生成整场面试的考察计划（大纲）。
     *
     * <p>仅在面试开始时调用一次，结果落库后指导后续逐轮出题。
     */
    @SystemMessage(fromResource = "prompts/interview/plan-system.txt")
    @UserMessage("目标题量：{{totalRounds}} 题\n\n面试难度：{{difficulty}}\n\n【简历内容】\n{{resumeText}}")
    Response<InterviewPlan> generatePlan(@V("jobHint") String jobHint,
                                         @V("jdHint") String jdHint,
                                         @V("totalRounds") int totalRounds,
                                         @V("difficulty") String difficulty,
                                         @V("resumeText") String resumeText);
}
