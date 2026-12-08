package com.orange.resume.ai.chat;

import com.orange.resume.ai.chat.tools.ResumeTool;
import com.orange.resume.ai.memory.DbChatMemoryStore;
import dev.langchain4j.memory.chat.ChatMemoryProvider;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.service.AiServices;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@RequiredArgsConstructor
public class ChatAiServiceConfig {

    /** 聊天记忆窗口上限，远大于历史条数上限，仅作为容器避免驱逐 */
    private static final int MEMORY_MAX_MESSAGES = 100;

    /** 单次对话允许的最大工具调用轮次，防止模型异常时无限重试 */
    private static final int MAX_TOOL_CALLING_ROUND_TRIPS = 8;

    /**
     * 以数据库为历史真源的聊天记忆存储。
     * 注入具体类型而非 ChatMemoryStore 接口：面试模块另有 InterviewChatMemoryStore
     * 实现同一接口，按接口注入会产生候选歧义导致启动失败。
     */
    private final DbChatMemoryStore chatMemoryStore;

    /**
     * 每个 memoryId（会话 ID）创建一个滑动窗口记忆，历史由 ChatMemoryStore 从数据库读取。
     * 该窗口只承载单轮对话（调用前驱逐），避免同一消息在上下文中重复出现。
     */
    @Bean
    public ChatMemoryProvider chatMemoryProvider() {
        return memoryId -> MessageWindowChatMemory.builder()
                .id(memoryId)
                .maxMessages(MEMORY_MAX_MESSAGES)
                .chatMemoryStore(chatMemoryStore)
                .build();
    }

    /** 构建对话助手，限定工具调用轮次与装配工具集 */
    @Bean
    public ChatAiService chatAiService(ChatMemoryProvider chatMemoryProvider,
                                       ResumeTool resumeTool,
                                       StreamingChatModel streamingChatModel) {
        return AiServices.builder(ChatAiService.class)
                .streamingChatModel(streamingChatModel)
                .chatMemoryProvider(chatMemoryProvider)
                .tools(resumeTool)
                .maxToolCallingRoundTrips(MAX_TOOL_CALLING_ROUND_TRIPS)
                .build();
    }
}