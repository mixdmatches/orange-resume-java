package com.orange.resume.ai.interview;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/**
 * 模拟面试的出题服务（流式）
 */
public interface InterviewQuestionAiService {

    /**
     * 提出当前轮次的问题（流式）。
     *
     * <p>返回 {@link TokenStream} 而非 {@code Flux<String>}，以便上层在
     * {@link TokenStream#onCompleteResponse} 回调中读取本次调用的 token 用量落库观测。
     *
     * @param memoryId 会话标识，用于定位本次面试的对话记忆
     * @param roundInput 本轮触发指令：首轮为开场指令，后续轮次为「请提出第 N 个问题」（历史问答由记忆还原，不在此携带）
     */
    @SystemMessage(fromResource = "prompts/interview/question-system.txt")
    TokenStream askQuestion(@MemoryId String memoryId,
                            @V("jobHint") String jobHint,
                            @V("jdHint") String jdHint,
                            @V("totalRounds") int totalRounds,
                            @V("difficulty") String difficulty,
                            @V("difficultyHint") String difficultyHint,
                            @V("roundIndex") int roundIndex,
                            @V("planHint") String planHint,
                            @UserMessage String roundInput);
}
