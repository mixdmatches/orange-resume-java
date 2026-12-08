package com.orange.resume.ai.interview;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.service.AiServices;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 模拟面试 AI 服务的装配配置
 */
@Configuration
public class InterviewAiServiceConfig {

    @Bean
    public InterviewAiService interviewAiService(ChatModel chatModel,
                                                 StreamingChatModel streamingChatModel) {
        return AiServices.builder(InterviewAiService.class)
                .chatModel(chatModel)
                .streamingChatModel(streamingChatModel)
                .build();
    }
}
