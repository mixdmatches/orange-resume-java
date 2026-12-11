package com.orange.resume.ai.interview;

import com.orange.resume.ai.interview.model.InterviewFinalResult;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/**
 * 模拟面试的结构化 AI 服务：综合总结与逐题评价。
 *
 * <p>采用单次调用，不挂对话记忆。出题走 {@link InterviewQuestionAiService}，
 * 两者拆分是为了避免记忆被无关调用污染。
 *
 * <p>方法返回 {@link Response} 而非裸结构化对象，以便上层从
 * {@link Response#tokenUsage()} 读取本次调用的 token 用量，落库用于成本观测。
 */
public interface InterviewAiService {

    /**
     * 生成面试最终结果（综合总结 + 逐题评价，结构化输出）。
     *
     * <p>一次调用产出全部评价，保证综合分与逐题分由同一次判断给出、彼此自洽。
     *
     * @return 包装了 {@link InterviewFinalResult} 与 token 用量的响应
     */
    @SystemMessage(fromResource = "prompts/interview/final-result-system.txt")
    @UserMessage("面试难度：{{difficulty}}\n\n{{allQaText}}")
    Response<InterviewFinalResult> generateFinal(@V("jobHint") String jobHint,
                                                 @V("jdHint") String jdHint,
                                                 @V("difficulty") String difficulty,
                                                 @V("allQaText") String allQaText);
}
