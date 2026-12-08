package com.orange.resume.ai.chat;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.memory.ChatMemoryAccess;

/**
 * 对话助手接口。实例由 ChatAiServiceConfig 显式构建，
 * 以便配置 @AiService 注解无法表达的 maxToolCallingRoundTrips。
 */
public interface ChatAiService extends ChatMemoryAccess {

    /**
     * 流式对话
     * @param memoryId    会话标识，用于定位本次调用的聊天记忆
     * @param userMessage 用户本次输入
     */
    @SystemMessage(fromResource = "prompts/chat/system.txt")
    TokenStream chat(@MemoryId String memoryId, @UserMessage String userMessage);
}