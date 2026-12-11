package com.orange.resume.ai.interview;

import com.orange.resume.ai.interview.memory.InterviewChatMemoryStore;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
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

    /**
     * 面试对话记忆的窗口上限。面试轮次通常在 10 轮以内，
     * 加上系统提示词与简历消息，容量远大于实际用量，仅作为容器避免驱逐。
     */
    private static final int MEMORY_MAX_MESSAGES = 100;

    /** 结构化服务：生成综合评价报告，不挂记忆 */
    @Bean
    public InterviewAiService interviewAiService(ChatModel chatModel,
                                                 StreamingChatModel streamingChatModel) {
        return AiServices.builder(InterviewAiService.class)
                .chatModel(chatModel)
                .streamingChatModel(streamingChatModel)
                .build();
    }

    /** 计划生成服务：面试开始时生成考察大纲，单次调用，不挂记忆 */
    @Bean
    public InterviewPlanAiService interviewPlanAiService(ChatModel chatModel) {
        return AiServices.builder(InterviewPlanAiService.class)
                .chatModel(chatModel)
                .build();
    }

    /**
     * 出题服务：挂面试专用记忆，历史问答由 InterviewChatMemoryStore 从库中还原。
     * 必须与结构化服务分属不同实例，否则未标注 @MemoryId 的方法会共用 DEFAULT 记忆。
     */
    @Bean
    public InterviewQuestionAiService interviewQuestionAiService(StreamingChatModel streamingChatModel,
                                                                 InterviewChatMemoryStore memoryStore) {
        return AiServices.builder(InterviewQuestionAiService.class)
                .streamingChatModel(streamingChatModel)
                .chatMemoryProvider(memoryId -> MessageWindowChatMemory.builder()
                        .id(memoryId)
                        .maxMessages(MEMORY_MAX_MESSAGES)
                        .chatMemoryStore(memoryStore)
                        .build())
                .build();
    }
}
