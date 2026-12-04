package com.orange.resume.service;

import com.orange.resume.pojo.dto.SendMessageRequest;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface ChatStreamService {

    /** 在 chat 会话中发送消息，SSE 流式返回 AI 回复（含 reasoning / tool_calling） */
    SseEmitter sendMessage(Long sessionId, SendMessageRequest dto);
}
