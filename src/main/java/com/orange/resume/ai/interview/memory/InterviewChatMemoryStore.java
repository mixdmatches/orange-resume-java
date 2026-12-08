package com.orange.resume.ai.interview.memory;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.orange.resume.mapper.AiSessionMessageMapper;
import com.orange.resume.mapper.InterviewSessionMapper;
import com.orange.resume.pojo.entity.AiSessionMessage;
import com.orange.resume.pojo.entity.InterviewSession;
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
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 模拟面试的聊天记忆存储：memoryId 即会话 ID
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InterviewChatMemoryStore implements ChatMemoryStore {

    private static final String KIND_QUESTION = "question";
    private static final String KIND_ANSWER = "answer";

    private final AiSessionMessageMapper messageMapper;
    private final InterviewSessionMapper interviewMapper;

    /**
     * 框架注入的系统提示词缓存，按会话隔离。
     * 内容随轮次变化（轮次号、难度提示），每轮出题前由门面层调用 {@link #reset} 清空，
     * 避免上一轮的系统消息残留到本轮。
     */
    private final Map<Long, SystemMessage> systemMessages = new ConcurrentHashMap<>();

    /**
     * 读取会话的面试对话历史：按轮次还原为「面试官提问 / 候选人作答」交替的消息序列。
     * 尚未作答的最后一题只有 AiMessage，其后的 user 消息由本轮出题请求提供。
     */
    @Override
    public List<ChatMessage> getMessages(Object memoryId) {
        Long sessionId = parseSessionId(memoryId);
        List<ChatMessage> messages = new ArrayList<>();
        if (sessionId == null) {
            return messages;
        }
        SystemMessage systemMessage = systemMessages.get(sessionId);
        if (systemMessage != null) {
            messages.add(systemMessage);
        }
        String resumeText = resumeText(sessionId);
        if (resumeText != null && !resumeText.isBlank()) {
            messages.add(UserMessage.from("候选人简历内容：\n" + resumeText));
        }
        messages.addAll(loadConversation(sessionId));
        return messages;
    }

    @Override
    public CompletableFuture<List<ChatMessage>> getMessagesAsync(Object memoryId) {
        return CompletableFuture.completedFuture(getMessages(memoryId));
    }

    /**
     * 仅记录框架注入的系统提示词，业务消息一律忽略：
     * 历史真源是库中的 question / answer 记录，由业务层在出题、提交回答时落库。
     */
    @Override
    public void updateMessages(Object memoryId, List<ChatMessage> messages) {
        Long sessionId = parseSessionId(memoryId);
        if (sessionId == null || messages == null) {
            return;
        }
        for (ChatMessage message : messages) {
            if (message instanceof SystemMessage systemMessage) {
                systemMessages.put(sessionId, systemMessage);
                return;
            }
        }
    }

    @Override
    public CompletableFuture<Void> updateMessagesAsync(Object memoryId, List<ChatMessage> messages) {
        updateMessages(memoryId, messages);
        return CompletableFuture.completedFuture(null);
    }

    /** 面试历史不可被框架清空：会话删除由会话管理流程自行清理 */
    @Override
    public void deleteMessages(Object memoryId) {
    }

    @Override
    public CompletableFuture<Void> deleteMessagesAsync(Object memoryId) {
        return CompletableFuture.completedFuture(null);
    }

    /** 每轮出题前清空系统提示词缓存，保证本轮注入的提示词不会与上一轮叠加 */
    public void reset(Object memoryId) {
        Long sessionId = parseSessionId(memoryId);
        if (sessionId != null) {
            systemMessages.remove(sessionId);
        }
    }

    /** 读取会话的简历原文，作为对话开头的上下文消息 */
    private String resumeText(Long sessionId) {
        InterviewSession interview = interviewMapper.selectById(sessionId);
        return interview == null ? null : interview.getResumeText();
    }

    /** 把库中 question / answer 消息按轮次还原为交替的对话消息 */
    private List<ChatMessage> loadConversation(Long sessionId) {
        List<AiSessionMessage> rows = messageMapper.selectList(Wrappers.<AiSessionMessage>lambdaQuery()
                .eq(AiSessionMessage::getSessionId, sessionId)
                .in(AiSessionMessage::getKind, List.of(KIND_QUESTION, KIND_ANSWER))
                .orderByAsc(AiSessionMessage::getId));

        List<ChatMessage> messages = new ArrayList<>(rows.size());
        for (AiSessionMessage row : rows) {
            String content = row.getContent();
            if (content == null || content.isBlank()) {
                continue;
            }
            if (KIND_QUESTION.equals(row.getKind())) {
                messages.add(AiMessage.from(content));
            } else {
                messages.add(UserMessage.from(content));
            }
        }
        return messages;
    }

    /** 把 memoryId 解析为会话 ID（非法值返回 null） */
    private Long parseSessionId(Object memoryId) {
        if (memoryId == null) {
            return null;
        }
        try {
            return Long.valueOf(String.valueOf(memoryId));
        } catch (NumberFormatException ex) {
            log.warn("非法的面试记忆 ID: {}", memoryId);
            return null;
        }
    }
}
