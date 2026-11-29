package com.orange.resume.ai;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Map;

/**
 * AI 调用相关的请求/响应模型，对齐 OpenAI /chat/completions 协议
 */
public final class AiModels {

    private AiModels() {
    }

    /** 聊天消息（role: system / user / assistant / tool） */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ChatMsg(
            String role,
            String content,
            @JsonProperty("tool_call_id") String toolCallId,
            @JsonProperty("tool_calls") List<ToolCall> toolCalls
    ) {
        public ChatMsg(String role, String content) {
            this(role, content, null, null);
        }
    }

    /** 模型可调用的函数工具定义 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record FnTool(String type, Function function) {
        public FnTool(String name, String description, Map<String, Object> parameters) {
            this("function", new Function(name, description, parameters));
        }

        @JsonInclude(JsonInclude.Include.NON_NULL)
        public record Function(String name, String description, Object parameters) {
        }
    }

    /** 模型返回的工具调用（流式中 arguments 为增量片段，需上层按 index 合并） */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ToolCall(
            Integer index,
            String id,
            String type,
            @JsonProperty("function") FnCall function
    ) {
        @JsonInclude(JsonInclude.Include.NON_NULL)
        public record FnCall(String name, String arguments) {
        }
    }

    /** 响应格式约束（json_object 要求模型输出合法 JSON） */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ResponseFormat(String type) {
        public static final ResponseFormat JSON_OBJECT = new ResponseFormat("json_object");
    }

    /** /chat/completions 请求体 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ChatRequest(
            String model,
            List<ChatMsg> messages,
            Boolean stream,
            Double temperature,
            @JsonProperty("max_tokens") Integer maxTokens,
            @JsonProperty("response_format") ResponseFormat responseFormat,
            List<FnTool> tools
    ) {
    }

    /** 流式响应解析后的单个 token */
    public record StreamToken(
            String content,
            String reasoning,
            List<ToolCall> toolCalls,
            String finishReason,
            boolean done
    ) {
        public static StreamToken doneToken() {
            return new StreamToken(null, null, null, null, true);
        }
    }
}
