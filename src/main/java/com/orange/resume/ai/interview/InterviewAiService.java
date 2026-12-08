package com.orange.resume.ai.interview;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;
import reactor.core.publisher.Flux;

/**
 * 模拟面试的声明式 AI 服务
 */
public interface InterviewAiService {

    /**
     * 第 1 轮出题（流式）。只依据简历提问，不带历史。
     */
    @SystemMessage(fromResource = "prompts/interview/first-question-system.txt")
    @UserMessage("候选人简历内容：\n{{resumeText}}")
    Flux<String> firstQuestion(@V("jobHint") String jobHint,
                               @V("jdHint") String jdHint,
                               @V("totalRounds") int totalRounds,
                               @V("difficulty") String difficulty,
                               @V("difficultyHint") String difficultyHint,
                               @V("resumeText") String resumeText);

    /**
     * 后续轮次出题（流式）。结合历史问答追问或切换考察维度。
     */
    @SystemMessage(fromResource = "prompts/interview/followup-question-system.txt")
    @UserMessage("""
            候选人简历内容：
            {{resumeText}}

            === 前面轮次的问答记录 ===
            {{historyText}}

            请提出第 {{roundIndex}} 个问题。""")
    Flux<String> followupQuestion(@V("jobHint") String jobHint,
                                  @V("jdHint") String jdHint,
                                  @V("totalRounds") int totalRounds,
                                  @V("difficulty") String difficulty,
                                  @V("difficultyHint") String difficultyHint,
                                  @V("roundIndex") int roundIndex,
                                  @V("historyLength") int historyLength,
                                  @V("resumeText") String resumeText,
                                  @V("historyText") String historyText);

    /**
     * 单题评价（结构化输出）。
     */
    @SystemMessage(fromResource = "prompts/interview/evaluate-answer-system.txt")
    @UserMessage("【面试问题】\n{{question}}\n\n【候选人回答】\n{{userAnswer}}")
    AnswerEvaluation evaluateAnswer(@V("roundIndex") int roundIndex,
                                    @V("totalRounds") int totalRounds,
                                    @V("jdHint") String jdHint,
                                    @V("question") String question,
                                    @V("userAnswer") String userAnswer);

    /**
     * 综合总结评分（结构化输出）。
     */
    @SystemMessage(fromResource = "prompts/interview/summary-system.txt")
    @UserMessage("面试难度：{{difficulty}}\n\n{{allQaText}}")
    InterviewSummaryResult generateSummary(@V("jobHint") String jobHint,
                                           @V("jdHint") String jdHint,
                                           @V("difficulty") String difficulty,
                                           @V("allQaText") String allQaText);
}
