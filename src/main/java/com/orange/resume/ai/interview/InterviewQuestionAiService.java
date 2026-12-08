package com.orange.resume.ai.interview;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;
import reactor.core.publisher.Flux;

/**
 * 模拟面试的出题服务（流式）
 */
public interface InterviewQuestionAiService {

    /**
     * 提出当前轮次的问题（流式）。
     *
     * @param memoryId 会话标识，用于定位本次面试的对话记忆
     * @param roundInput 本轮触发指令：首轮为开场指令，后续轮次附带上一题的回答
     */
    @SystemMessage(fromResource = "prompts/interview/question-system.txt")
    Flux<String> askQuestion(@MemoryId String memoryId,
                             @V("jobHint") String jobHint,
                             @V("jdHint") String jdHint,
                             @V("totalRounds") int totalRounds,
                             @V("difficulty") String difficulty,
                             @V("difficultyHint") String difficultyHint,
                             @V("roundIndex") int roundIndex,
                             @UserMessage String roundInput);
}
