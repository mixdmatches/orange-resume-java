package com.orange.resume.ai.interview;

import com.orange.resume.ai.interview.model.AnswerEvaluation;
import com.orange.resume.ai.interview.model.InterviewSummaryResult;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/**
 * 模拟面试的结构化 AI 服务：单题评价与综合总结。
 *
 * <p>这两个方法都是单次调用，不需要对话记忆。出题走
 * {@link InterviewQuestionAiService}，两者拆分是为了避免记忆被无关调用污染。
 */
public interface InterviewAiService {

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
