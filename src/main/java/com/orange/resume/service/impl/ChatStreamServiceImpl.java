package com.orange.resume.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orange.resume.ai.AiClient;
import com.orange.resume.ai.AiModels;
import com.orange.resume.ai.prompt.AiPrompts;
import com.orange.resume.common.exception.BizException;
import com.orange.resume.common.result.ErrorCode;
import com.orange.resume.mapper.AiSessionMapper;
import com.orange.resume.mapper.AiSessionMessageMapper;
import com.orange.resume.mapper.ResumeMapper;
import com.orange.resume.pojo.dto.SendMessageRequest;
import com.orange.resume.pojo.entity.AiSession;
import com.orange.resume.pojo.entity.AiSessionMessage;
import com.orange.resume.pojo.entity.Resume;
import com.orange.resume.pojo.vo.AiCredentialsVO;
import com.orange.resume.service.AiConfigService;
import com.orange.resume.service.AiSessionService;
import com.orange.resume.service.ChatStreamService;
import com.orange.resume.utils.PromptTemplate;
import com.orange.resume.utils.SseHelper;
import com.orange.resume.utils.TimeUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Chat 会话流式对话实现：手动实现 Agent tool-calling 循环（无 LangChain），
 * 直连模型并自行解析 SSE，完整保留 reasoning / content / tool_calls。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatStreamServiceImpl implements ChatStreamService {

    private static final String DEFAULT_SESSION_TITLE = "新对话";
    private static final int TITLE_MAX_LENGTH = 50;
    private static final int MAX_HISTORY_MESSAGES = 20;
    private static final int MAX_TOOL_ROUNDS = 8;

    private final AiClient aiClient;
    private final AiConfigService aiConfigService;
    private final AiSessionService aiSessionService;
    private final AiSessionMapper sessionMapper;
    private final AiSessionMessageMapper messageMapper;
    private final ResumeMapper resumeMapper;
    private final ObjectMapper objectMapper;
    private final SseHelper sseHelper;

    /** Agent 可调用的工具定义（每轮请求都携带） */
    private static final List<AiModels.FnTool> TOOLS = List.of(
            new AiModels.FnTool("get_resume",
                    "获取用户一份简历的完整结构化内容。需要分析、评分、修改简历时调用。不传 resumeId 则使用当前会话关联的简历。",
                    Map.of("type", "object",
                            "properties", Map.of("resumeId", Map.of("type", "string", "description", "简历ID，不传则使用当前会话绑定的简历")))),
            new AiModels.FnTool("list_resumes",
                    "列出当前用户拥有的所有简历（ID、标题、更新时间）。当用户提到\"我的简历\"但未指定具体哪份时调用。",
                    Map.of("type", "object", "properties", Map.of()))
    );

    @Override
    public SseEmitter sendMessage(Integer userId, Long sessionId, SendMessageRequest dto) {
        AiSession session = aiSessionService.findOwnedSession(userId, sessionId);
        if (!"chat".equals(session.getType())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该会话不是对话类型，无法发送消息");
        }
        String providerId = aiConfigService.resolveSelectedProviderId(userId);
        AiCredentialsVO cred = aiConfigService.resolveCredentials(userId, providerId);

        // 落库：用户消息 + 会话 provider/model（首条消息改标题）
        boolean isFirst = DEFAULT_SESSION_TITLE.equals(session.getTitle());
        AiSessionMessage userMsg = new AiSessionMessage();
        userMsg.setSessionId(sessionId);
        userMsg.setRole("user");
        userMsg.setKind("normal");
        userMsg.setContent(dto.content());
        messageMapper.insert(userMsg);

        session.setProviderId(providerId);
        session.setModelId(cred.modelId());
        if (isFirst) {
            String title = dto.content().trim();
            session.setTitle(title.length() > TITLE_MAX_LENGTH ? title.substring(0, TITLE_MAX_LENGTH) : title);
        }
        sessionMapper.updateById(session);

        // 落库：assistant 占位消息
        AiSessionMessage assistantMsg = new AiSessionMessage();
        assistantMsg.setSessionId(sessionId);
        assistantMsg.setRole("assistant");
        assistantMsg.setKind("normal");
        assistantMsg.setContent("");
        assistantMsg.setStreamStatus("streaming");
        messageMapper.insert(assistantMsg);

        List<AiModels.ChatMsg> messages = buildContext(sessionId, dto.resumeText());
        SseEmitter emitter = sseHelper.create();
        Long assistantMsgId = assistantMsg.getId();
        sseHelper.execute(() -> runStream(emitter, userId, session, cred, providerId, messages, assistantMsgId));
        return emitter;
    }

    /** 执行流式对话循环（可能多轮 tool-calling），推送 SSE 并收尾落库 */
    private void runStream(SseEmitter emitter, Integer userId, AiSession session, AiCredentialsVO cred,
                           String providerId, List<AiModels.ChatMsg> messages, Long assistantMsgId) {
        StringBuilder fullContent = new StringBuilder();
        List<ToolCallRecord> toolCallRecords = new ArrayList<>();
        AtomicBoolean settled = new AtomicBoolean(false);
        AtomicBoolean cancelled = new AtomicBoolean(false);

        sseHelper.onFinalize(emitter, () -> {
            cancelled.set(true);
            if (settled.compareAndSet(false, true)) {
                finalize(assistantMsgId, session, providerId, cred, fullContent.toString(), toolCallRecords, "failed", "客户端断开连接");
            }
        });

        try {
            sseHelper.send(emitter, Map.of("type", "start"));
            List<AiModels.ChatMsg> ctx = new ArrayList<>(messages);
            for (int round = 0; round < MAX_TOOL_ROUNDS; round++) {
                if (cancelled.get()) return;
                RoundResult result = consumeRound(cred, ctx, emitter, fullContent);
                if (result.toolCalls().isEmpty()) {
                    break; // 无工具调用，模型给出了最终回答
                }
                // 追加本轮 assistant(tool_calls) 与各 tool 结果到上下文，进入下一轮
                ctx.add(new AiModels.ChatMsg("assistant", result.content(), null, toToolCalls(result.toolCalls())));
                for (ToolCallAccum tc : result.toolCalls()) {
                    if (cancelled.get()) return;
                    String argsJson = tc.arguments.toString();
                    String output = executeTool(tc.name, argsJson, session, userId);
                    toolCallRecords.add(new ToolCallRecord(tc.name, parseArgs(argsJson), output));
                    ctx.add(new AiModels.ChatMsg("tool", output, tc.id, null));
                }
            }
            if (settled.compareAndSet(false, true)) {
                finalize(assistantMsgId, session, providerId, cred, fullContent.toString(), toolCallRecords, "done", null);
            }
            sseHelper.send(emitter, Map.of("type", "done", "messageId", String.valueOf(assistantMsgId)));
            sseHelper.complete(emitter);
        } catch (Exception ex) {
            String msg = safeMessage(ex);
            if (settled.compareAndSet(false, true)) {
                finalize(assistantMsgId, session, providerId, cred, fullContent.toString(), toolCallRecords, "failed", msg);
            }
            sseHelper.sendErrorAndComplete(emitter, Map.of("type", "error", "error", msg));
        }
    }

    /** 消费单轮流式响应：推送 reasoning/content 增量，累积 content 与 tool_calls */
    private RoundResult consumeRound(AiCredentialsVO cred, List<AiModels.ChatMsg> messages,
                                     SseEmitter emitter, StringBuilder fullContent) {
        StringBuilder contentBuf = new StringBuilder();
        Map<Integer, ToolCallAccum> accum = new LinkedHashMap<>();
        var req = new AiModels.ChatRequest(null, messages, null, null, null, null, TOOLS);
        for (AiModels.StreamToken token : aiClient.stream(cred, req).toIterable()) {
            if (token.done()) break;
            if (token.reasoning() != null) {
                sseHelper.send(emitter, Map.of("type", "reasoning", "content", token.reasoning()));
            }
            if (token.content() != null) {
                contentBuf.append(token.content());
                fullContent.append(token.content());
                sseHelper.send(emitter, Map.of("type", "content", "content", token.content()));
            }
            if (token.toolCalls() != null) {
                mergeToolCalls(accum, token.toolCalls());
            }
        }
        return new RoundResult(contentBuf.toString(), new ArrayList<>(accum.values()));
    }

    /** 按 index 合并流式 tool_calls 增量片段（id/name 仅首帧有，arguments 逐帧拼接） */
    private void mergeToolCalls(Map<Integer, ToolCallAccum> accum, List<AiModels.ToolCall> calls) {
        for (AiModels.ToolCall tc : calls) {
            if (tc.index() == null) continue;
            ToolCallAccum a = accum.computeIfAbsent(tc.index(), ToolCallAccum::new);
            if (tc.id() != null) a.id = tc.id();
            if (tc.function() != null) {
                if (tc.function().name() != null) a.name = tc.function().name();
                if (tc.function().arguments() != null) a.arguments.append(tc.function().arguments());
            }
        }
    }

    /** 组装 LLM 上下文：system prompt + 最近 20 条历史（排除失败与空 assistant） */
    private List<AiModels.ChatMsg> buildContext(Long sessionId, String resumeText) {
        List<AiSessionMessage> rows = messageMapper.selectList(Wrappers.<AiSessionMessage>lambdaQuery()
                .eq(AiSessionMessage::getSessionId, sessionId)
                .ne(AiSessionMessage::getStreamStatus, "failed")
                .apply("NOT (role = 'assistant' AND content = '')")
                .orderByDesc(AiSessionMessage::getId)
                .last("LIMIT " + MAX_HISTORY_MESSAGES));
        List<AiModels.ChatMsg> history = new ArrayList<>();
        for (int i = rows.size() - 1; i >= 0; i--) {
            AiSessionMessage m = rows.get(i);
            history.add(new AiModels.ChatMsg(m.getRole(), m.getContent()));
        }
        List<AiModels.ChatMsg> messages = new ArrayList<>();
        messages.add(new AiModels.ChatMsg("system", buildSystemPrompt(resumeText)));
        messages.addAll(history);
        return messages;
    }

    /** 构造 system prompt：注入简历文本或提示语，渲染 CHAT_SYSTEM 的 {resumeSection} */
    private String buildSystemPrompt(String resumeText) {
        String resumeSection = (resumeText != null && !resumeText.isBlank())
                ? "\n用户的当前简历内容如下：\n<resume>\n" + resumeText + "\n</resume>\n"
                : "\n用户尚未提供简历内容。如果需要分析简历，请先询问用户提供简历文本。\n";
        return PromptTemplate.render(AiPrompts.CHAT_SYSTEM, Map.of("resumeSection", resumeSection));
    }

    /** 执行模型请求的工具调用，返回工具输出文本 */
    private String executeTool(String name, String argsJson, AiSession session, Integer userId) {
        try {
            JsonNode args = objectMapper.readTree(argsJson == null || argsJson.isBlank() ? "{}" : argsJson);
            return switch (name) {
                case "get_resume" -> getResume(textOrNull(args, "resumeId"), session, userId);
                case "list_resumes" -> listResumes(userId);
                default -> "未知工具";
            };
        } catch (Exception ex) {
            return "工具执行失败：" + safeMessage(ex);
        }
    }

    /** 获取一份简历的完整结构化内容（工具 get_resume） */
    private String getResume(String resumeId, AiSession session, Integer userId) throws Exception {
        String id = (resumeId == null || resumeId.isBlank()) ? session.getResumeId() : resumeId;
        if (id == null || id.isBlank()) {
            return "当前会话未绑定简历，请提示用户先选择一份简历";
        }
        Resume resume = resumeMapper.selectOne(Wrappers.<Resume>lambdaQuery()
                .eq(Resume::getId, id).eq(Resume::getUserId, userId).last("LIMIT 1"));
        if (resume == null) {
            return "未找到简历「" + id + "」";
        }
        return objectMapper.writeValueAsString(Map.of(
                "id", resume.getId(),
                "title", resume.getTitle(),
                "templateId", resume.getTemplateId(),
                "content", resume.getContent() == null ? Map.of() : resume.getContent()));
    }

    /** 列出用户所有简历（工具 list_resumes） */
    private String listResumes(Integer userId) throws Exception {
        List<Resume> rows = resumeMapper.selectList(Wrappers.<Resume>lambdaQuery()
                .eq(Resume::getUserId, userId).orderByDesc(Resume::getUpdatedAt));
        List<Map<String, Object>> list = new ArrayList<>();
        for (Resume r : rows) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", r.getId());
            m.put("title", r.getTitle());
            m.put("updatedAt", TimeUtil.toInstant(r.getUpdatedAt()));
            list.add(m);
        }
        return objectMapper.writeValueAsString(list);
    }

    /** 收尾落库：更新 assistant 消息内容/状态/工具记录，回写会话 provider/model */
    private void finalize(Long assistantMsgId, AiSession session, String providerId, AiCredentialsVO cred,
                          String content, List<ToolCallRecord> toolCalls, String status, String errorMessage) {
        AiSessionMessage msg = new AiSessionMessage();
        msg.setId(assistantMsgId);
        msg.setContent(content);
        msg.setStreamStatus(status);
        msg.setErrorMessage("failed".equals(status) ? errorMessage : null);
        if (!toolCalls.isEmpty()) {
            msg.setToolCalls(toolCalls);
        }
        messageMapper.updateById(msg);
        session.setProviderId(providerId);
        session.setModelId(cred.modelId());
        sessionMapper.updateById(session);
    }

    /** 累积的工具调用转为请求体格式（index 置空，不序列化） */
    private List<AiModels.ToolCall> toToolCalls(List<ToolCallAccum> accums) {
        return accums.stream().map(a -> new AiModels.ToolCall(null, a.id, "function",
                new AiModels.ToolCall.FnCall(a.name, a.arguments.toString()))).toList();
    }

    /** 取 JSON 字段文本，缺失或为 null 时返回 null */
    private String textOrNull(JsonNode node, String field) {
        JsonNode v = node.path(field);
        return (v.isMissingNode() || v.isNull()) ? null : v.asText();
    }

    /** 解析工具参数 JSON 为对象（失败返回空 Map） */
    private Object parseArgs(String argsJson) {
        if (argsJson == null || argsJson.isBlank()) return Map.of();
        try {
            return objectMapper.readValue(argsJson, Object.class);
        } catch (Exception ex) {
            return Map.of();
        }
    }

    private String safeMessage(Throwable ex) {
        String msg = ex.getMessage();
        return (msg != null && !msg.isBlank()) ? msg : "AI 服务调用失败";
    }

    /** 单轮消费结果 */
    private record RoundResult(String content, List<ToolCallAccum> toolCalls) {
    }

    /** 单个工具调用的流式增量累积器 */
    private static class ToolCallAccum {
        final int index;
        String id;
        String name;
        final StringBuilder arguments = new StringBuilder();

        ToolCallAccum(int index) {
            this.index = index;
        }
    }

    /** 工具调用记录（落库 + 推 SSE） */
    private record ToolCallRecord(String name, Object args, String output) {
    }
}
