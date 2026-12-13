package com.orange.resume.ai.interview;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;

/** 模拟面试的出题服务（流式） */
public interface InterviewQuestionAiService {

    /** 提出当前轮次的问题（流式） */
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
