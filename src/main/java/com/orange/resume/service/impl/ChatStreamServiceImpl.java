package com.orange.resume.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orange.resume.ai.chat.ChatAiService;
import com.orange.resume.ai.memory.ChatHistorySnapshot;
import com.orange.resume.common.exception.BizException;
import com.orange.resume.common.result.ErrorCode;
import com.orange.resume.mapper.AiSessionMapper;
import com.orange.resume.mapper.AiSessionMessageMapper;
import com.orange.resume.pojo.entity.AiSession;
import com.orange.resume.pojo.entity.AiSessionMessage;
import com.orange.resume.service.AiSessionService;
import com.orange.resume.service.ChatStreamService;
import com.orange.resume.utils.SseHelper;
import com.orange.resume.utils.TimeUtil;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.output.TokenUsage;
import dev.langchain4j.service.tool.ToolExecution;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatStreamServiceImpl implements ChatStreamService {

    private static final String CHAT_TYPE = "chat";
    private static final String DEFAULT_SESSION_TITLE = "新对话";
    private static final int TITLE_MAX_LENGTH = 50;
    private static final int MAX_TOOL_OUTPUT_LENGTH = 200;

    private static final String STATUS_STREAMING = "streaming";
    private static final String STATUS_DONE = "done";
    private static final String STATUS_FAILED = "failed";

    private static final String CLIENT_DISCONNECTED = "客户端断开连接";
    private static final String DEFAULT_ERROR_MESSAGE = "AI 服务调用失败";

    private final ChatAiService chatAiService;
    private final AiSessionService aiSessionService;
    private final AiSessionMapper sessionMapper;
    private final AiSessionMessageMapper messageMapper;
    private final ObjectMapper objectMapper;
    private final SseHelper sseHelper;

    /** 发送用户消息：落库用户消息与 assistant 占位行后，由专用线程池异步流式对话 */
    @Override
    public SseEmitter sendMessage(Long sessionId, String content) {
        AiSession session = aiSessionService.findOwnedSession(sessionId);
        if (!CHAT_TYPE.equals(session.getType())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该会话不是对话类型，无法发送消息");
        }
        updateTitleIfFirst(session, content);
        Long userMsgId = saveUserMessage(sessionId, content);
        Long assistantMsgId = saveAssistantPlaceholder(sessionId);

        SseEmitter emitter = new SseEmitter(0L);
        sseHelper.execute(() -> streamChat(emitter, session, content, userMsgId, assistantMsgId));
        return emitter;
    }

    /** 执行流式对话：注册回调后交给框架驱动，工具循环由 LangChain4j 自动完成 */
    private void streamChat(SseEmitter emitter, AiSession session, String userContent,
                            Long userMsgId, Long assistantMsgId) {
        StreamSession stream = new StreamSession(emitter, session.getId(), userMsgId, assistantMsgId);
        sseHelper.onFinalize(emitter, stream::settleByClientDisconnect);

        String memoryId = String.valueOf(session.getId());
        ChatHistorySnapshot.open();
        try {
            sseHelper.send(emitter, Map.of("type", "start"));
            chatAiService.chat(memoryId, userContent)
                    .onPartialThinking(thinking -> sseHelper.send(emitter,
                            Map.of("type", "reasoning", "content", thinking.text())))
                    .onPartialResponse(stream::appendToken)
                    .onToolExecuted(stream::recordToolCall)
                    .onCompleteResponse(stream::settleSuccess)
                    .onError(stream::settleFailure)
                    .start();
        } catch (Exception ex) {
            stream.settleFailure(ex);
        }
    }

    /** 单次流式对话的运行时状态：累积回复内容、工具记录，并保证收尾只执行一次 */
    private final class StreamSession {

        private final SseEmitter emitter;
        private final Long sessionId;
        private final Long userMsgId;
        private final Long assistantMsgId;
        private final StringBuilder content = new StringBuilder();
        private final List<ToolCallRecord> toolCalls = new ArrayList<>();
        private final AtomicBoolean settled = new AtomicBoolean(false);
        private TokenUsage tokenUsage;

        private StreamSession(SseEmitter emitter, Long sessionId, Long userMsgId, Long assistantMsgId) {
            this.emitter = emitter;
            this.sessionId = sessionId;
            this.userMsgId = userMsgId;
            this.assistantMsgId = assistantMsgId;
        }

        /** 收到一个回复片段：累积全文并推送 SSE 帧 */
        private void appendToken(String token) {
            content.append(token);
            sseHelper.send(emitter, Map.of("type", "content", "content", token));
        }

        /** 记录一次工具调用结果：推送 tool_call/tool_result 事件并随消息落库，output 超长截断 */
        private void recordToolCall(ToolExecution execution) {
            String name = execution.request().name();
            Object args = parseArgs(execution.request().arguments());
            String output = execution.result();
            log.info("工具调用完成: {} 参数: {} 结果长度: {}", name, args, output == null ? 0 : output.length());

            String stored = output;
            if (stored != null && stored.length() > MAX_TOOL_OUTPUT_LENGTH) {
                stored = stored.substring(0, MAX_TOOL_OUTPUT_LENGTH) + "...(已截断)";
            }
            sseHelper.send(emitter, Map.of("type", "tool_call", "name", name, "args", args));
            sseHelper.send(emitter, Map.of("type", "tool_result", "name", name, "output", output == null ? "" : output));
            toolCalls.add(new ToolCallRecord(name, args, stored, STATUS_DONE));
        }

        /** 正常结束：记录 token 用量、落库为 done，推送 done 帧并关闭连接 */
        private void settleSuccess(ChatResponse response) {
            if (!settled.compareAndSet(false, true)) {
                return;
            }
            tokenUsage = response.tokenUsage();
            persist(STATUS_DONE, null);
            sseHelper.send(emitter, Map.of("type", "done", "messageId", String.valueOf(assistantMsgId)));
            emitter.complete();
        }

        /** 异常结束：落库为 failed，推送 error 帧并关闭连接 */
        private void settleFailure(Throwable error) {
            if (!settled.compareAndSet(false, true)) {
                return;
            }
            String message = safeMessage(error);
            persist(STATUS_FAILED, message);
            sseHelper.sendErrorAndComplete(emitter, Map.of("type", "error", "error", message));
        }

        /** 客户端断开/超时：仅落库为 failed，连接已不可用无需推送 */
        private void settleByClientDisconnect() {
            if (settled.compareAndSet(false, true)) {
                persist(STATUS_FAILED, CLIENT_DISCONNECTED);
            }
        }

        /** 把当前累积的内容、状态与工具记录写回 assistant 消息，并把用户消息标记为完成 */
        private void persist(String status, String errorMessage) {
            AiSessionMessage msg = new AiSessionMessage();
            msg.setId(assistantMsgId);
            msg.setContent(content.toString());
            msg.setStreamStatus(status);
            msg.setErrorMessage(errorMessage);
            if (tokenUsage != null) {
                msg.setPromptTokens(tokenUsage.inputTokenCount());
                msg.setCompletionTokens(tokenUsage.outputTokenCount());
            }
            if (!toolCalls.isEmpty()) {
                msg.setToolCalls(toolCalls);
            }
            messageMapper.updateById(msg);

            AiSessionMessage userMsg = new AiSessionMessage();
            userMsg.setId(userMsgId);
            userMsg.setStreamStatus(STATUS_DONE);
            messageMapper.updateById(userMsg);

            ChatHistorySnapshot.close();
        }
    }

    /** 首条消息时用其内容作为会话标题（超长截断），仅定向更新标题与更新时间 */
    private void updateTitleIfFirst(AiSession session, String content) {
        if (!DEFAULT_SESSION_TITLE.equals(session.getTitle())) {
            return;
        }
        String title = content.trim();
        title = title.length() > TITLE_MAX_LENGTH ? title.substring(0, TITLE_MAX_LENGTH) : title;
        sessionMapper.update(null, Wrappers.<AiSession>lambdaUpdate()
                .eq(AiSession::getId, session.getId())
                .set(AiSession::getTitle, title)
                .set(AiSession::getUpdatedAt, TimeUtil.nowUtc()));
        session.setTitle(title);
    }

    /** 落库用户消息，初始为 streaming 状态使其不出现在本轮上下文中，收尾时置为 done */
    private Long saveUserMessage(Long sessionId, String content) {
        AiSessionMessage msg = new AiSessionMessage();
        msg.setSessionId(sessionId);
        msg.setRole("user");
        msg.setKind("normal");
        msg.setContent(content);
        msg.setStreamStatus(STATUS_STREAMING);
        messageMapper.insert(msg);
        return msg.getId();
    }

    /** 落库 assistant 占位消息，返回其 ID 供后续更新 */
    private Long saveAssistantPlaceholder(Long sessionId) {
        AiSessionMessage msg = new AiSessionMessage();
        msg.setSessionId(sessionId);
        msg.setRole("assistant");
        msg.setKind("normal");
        msg.setContent("");
        msg.setStreamStatus(STATUS_STREAMING);
        messageMapper.insert(msg);
        return msg.getId();
    }

    /** 解析工具参数 JSON 为对象（失败返回空 Map） */
    private Object parseArgs(String argsJson) {
        if (argsJson == null || argsJson.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(argsJson, Object.class);
        } catch (Exception ex) {
            return Map.of();
        }
    }

    /** 提取异常信息，为空时返回兜底文案 */
    private String safeMessage(Throwable ex) {
        String msg = ex.getMessage();
        return (msg != null && !msg.isBlank()) ? msg : DEFAULT_ERROR_MESSAGE;
    }

    /** 工具调用记录（落库，字段名与前端 ToolCallInfo 对齐） */
    private record ToolCallRecord(String name, Object args, String output, String status) {
    }
}