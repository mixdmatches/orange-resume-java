package com.orange.resume.service;

import com.orange.resume.pojo.dto.SendMessageRequest;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Chat 会话流式对话业务接口
 */
public interface ChatStreamService {

    /** 在 chat 会话中发送消息，SSE 流式返回 AI 回复（含 reasoning / tool_calling） */
    SseEmitter sendMessage(Integer userId, Long sessionId, SendMessageRequest dto);
}
