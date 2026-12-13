package com.orange.resume.ai.chat;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.memory.ChatMemoryAccess;

/** 对话助手接口。实例由 ChatAiServiceConfig 显式构建， */
public interface ChatAiService extends ChatMemoryAccess {

    /** 流式对话 */
    @SystemMessage(fromResource = "prompts/chat/system.txt")
    TokenStream chat(@MemoryId String memoryId, @UserMessage String userMessage);
}