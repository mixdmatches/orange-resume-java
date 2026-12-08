package com.orange.resume.ai.memory;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.orange.resume.mapper.AiSessionMessageMapper;
import com.orange.resume.pojo.entity.AiSessionMessage;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 以数据库为历史真源的聊天记忆存储：memoryId 即会话 ID。
 * 只负责把已完成的对话读给模型，写入由业务层在关键节点控制，
 * 避免框架把工具中间轮、异常输出等内部态当成历史落库。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DbChatMemoryStore implements ChatMemoryStore {

    private static final String STATUS_FAILED = "failed";
    private static final String STATUS_STREAMING = "streaming";
    private static final int MAX_HISTORY_MESSAGES = 20;
    private static final String ROLE_SYSTEM = "system";
    private static final String ROLE_ASSISTANT = "assistant";

    private final AiSessionMessageMapper messageMapper;

    /**
     * 读取会话最近的可用历史：剔除失败消息、未完成消息与空 assistant 占位，
     * 并按时间正序返回。兜底修复脏数据：连续 assistant 只保留最后一条。
     * 同一轮对话内的重复回读命中线程本地快照，避免放大为多次 SQL。
     */
    @Override
    public List<ChatMessage> getMessages(Object memoryId) {
        Long sessionId = parseSessionId(memoryId);
        if (sessionId == null) {
            return new ArrayList<>();
        }
        ChatHistorySnapshot snapshot = ChatHistorySnapshot.current();
        if (snapshot != null && snapshot.messages() != null) {
            return new ArrayList<>(snapshot.messages());
        }
        List<AiSessionMessage> rows = messageMapper.selectList(Wrappers.<AiSessionMessage>lambdaQuery()
                .eq(AiSessionMessage::getSessionId, sessionId)
                .notIn(AiSessionMessage::getStreamStatus, STATUS_FAILED, STATUS_STREAMING)
                .apply("NOT (role = 'assistant' AND content = '')")
                .orderByDesc(AiSessionMessage::getId)
                .last("LIMIT " + MAX_HISTORY_MESSAGES));
        List<ChatMessage> messages = new ArrayList<>(rows.size());
        for (int i = rows.size() - 1; i >= 0; i--) {
            messages.add(toChatMessage(rows.get(i)));
        }
        List<ChatMessage> sanitized = sanitize(messages);
        if (snapshot != null) {
            snapshot.cache(sanitized);
        }
        return new ArrayList<>(sanitized);
    }

    /** 兜底清洗历史：连续 assistant 只保留最后一条，其余丢弃，避免非法上下文持续污染模型 */
    private List<ChatMessage> sanitize(List<ChatMessage> messages) {
        List<ChatMessage> result = new ArrayList<>(messages.size());
        for (ChatMessage message : messages) {
            boolean currentIsAssistant = message instanceof AiMessage;
            boolean lastIsAssistant = !result.isEmpty() && result.get(result.size() - 1) instanceof AiMessage;
            if (currentIsAssistant && lastIsAssistant) {
                result.remove(result.size() - 1);
            }
            result.add(message);
        }
        return result;
    }

    /**
     * 空实现：框架每次窗口变化都会回调，其中包含系统消息、工具中间轮等内部态，
     * 若在此落库会污染历史。历史写入统一由 ChatStreamServiceImpl 按轮次完成。
     */
    @Override
    public void updateMessages(Object memoryId, List<ChatMessage> messages) {
    }

    /**
     * 空实现：evictChatMemory 仅驱逐内存实例，不应删除用户真实历史；
     * 会话删除时由会话管理流程自行清理。
     */
    @Override
    public void deleteMessages(Object memoryId) {
    }

    /** 把 memoryId 解析为会话 ID（非法值返回 null） */
    private Long parseSessionId(Object memoryId) {
        if (memoryId == null) {
            return null;
        }
        try {
            return Long.valueOf(String.valueOf(memoryId));
        } catch (NumberFormatException ex) {
            log.warn("非法的聊天记忆 ID: {}", memoryId);
            return null;
        }
    }

    /** 将库中消息按角色还原为 LangChain4j 消息对象 */
    private ChatMessage toChatMessage(AiSessionMessage message) {
        String content = message.getContent() == null ? "" : message.getContent();
        String role = message.getRole() == null ? "" : message.getRole();
        if (ROLE_SYSTEM.equals(role)) {
            return SystemMessage.from(content);
        }
        if (ROLE_ASSISTANT.equals(role)) {
            return AiMessage.from(content);
        }
        return UserMessage.from(content);
    }
}