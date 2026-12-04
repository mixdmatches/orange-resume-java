package com.orange.resume.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orange.resume.common.exception.BizException;
import com.orange.resume.common.result.ErrorCode;
import com.orange.resume.config.AiModelProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * AI 大模型调用客户端：基于 WebClient 直连 OpenAI 兼容协议。
 * 自行解析原始 SSE 流以保留 reasoning_content 等模型原生字段。
 */
@Component
public class AiClient {

    private static final String COMPLETIONS_PATH = "/chat/completions";

    private final WebClient webClient;
    private final ObjectMapper objectMapper;
    private final AiModelProperties aiModelProperties;

    public AiClient(WebClient.Builder webClientBuilder, ObjectMapper objectMapper,
                    AiModelProperties aiModelProperties) {
        this.webClient = webClientBuilder.build();
        this.objectMapper = objectMapper;
        this.aiModelProperties = aiModelProperties;
    }

    /** 非流式调用，返回模型输出的文本 content */
    public String chat(AiModels.ChatRequest request) {
        return extractContent(postForString(withModel(request, false)));
    }

    /** 非流式调用并要求返回 JSON，返回原始 JSON 文本（上层自行反序列化与兜底） */
    public String chatJson(AiModels.ChatRequest request) {
        var req = new AiModels.ChatRequest(
                null, request.messages(), request.stream(), request.temperature(),
                request.maxTokens(), AiModels.ResponseFormat.JSON_OBJECT, request.tools());
        return postForString(withModel(req, false));
    }

    /** 发起非流式请求并返回原始响应体文本 */
    private String postForString(Object body) {
        return webClient.post()
                .uri(resolveUrl(aiModelProperties.baseUrl()))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + aiModelProperties.apiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .retrieve()
                .bodyToMono(String.class)
                .onErrorMap(this::translateError)
                .block();
    }

    /** 流式调用，返回 token 流（content / reasoning / toolCalls / finishReason，末尾带 done） */
    public Flux<AiModels.StreamToken> stream(AiModels.ChatRequest request) {
        var body = withModel(request, true);
        return webClient.post()
                .uri(resolveUrl(aiModelProperties.baseUrl()))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + aiModelProperties.apiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .retrieve()
                .bodyToFlux(String.class)
                .takeWhile(line -> !isDoneLine(line))
                .mapNotNull(this::parseToken)
                .concatWith(Mono.fromCallable(AiModels.StreamToken::doneToken))
                .onErrorMap(this::translateError);
    }

    /** 拼接完整请求地址：baseUrl 已含 /chat/completions 则直接使用，否则补全 */
    private String resolveUrl(String baseUrl) {
        String normalized = baseUrl.endsWith("/")
                ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        return normalized.endsWith(COMPLETIONS_PATH)
                ? normalized : normalized + COMPLETIONS_PATH;
    }

    /** 注入服务端配置的模型 ID 与 stream 标记 */
    private AiModels.ChatRequest withModel(AiModels.ChatRequest req, boolean stream) {
        return new AiModels.ChatRequest(
                aiModelProperties.modelName(), req.messages(), stream,
                req.temperature(), req.maxTokens(), req.responseFormat(), req.tools());
    }

    /** 解析单行 SSE 帧（data: {...}）为 StreamToken，无效行返回 null */
    private AiModels.StreamToken parseToken(String line) {
        String payload = line.trim();
        if (payload.startsWith("data:")) {
            payload = payload.substring(5).trim();
        }
        if (payload.isEmpty() || payload.startsWith("[DONE]")) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(payload);
            JsonNode choice = root.path("choices").path(0);
            JsonNode delta = choice.path("delta");
            String content = text(delta, "content");
            String reasoning = text(delta, "reasoning_content");
            String finishReason = text(choice, "finish_reason");
            List<AiModels.ToolCall> toolCalls = parseToolCalls(delta.path("tool_calls"));
            if (content == null && reasoning == null && toolCalls == null && finishReason == null) {
                return null;
            }
            return new AiModels.StreamToken(content, reasoning, toolCalls, finishReason, false);
        } catch (Exception ex) {
            return null; // 单行解析失败不中断整体流
        }
    }

    /** 解析流式工具调用增量（arguments 为片段，合并由上层负责） */
    private List<AiModels.ToolCall> parseToolCalls(JsonNode node) {
        if (!node.isArray() || node.isEmpty()) {
            return null;
        }
        return objectMapper.convertValue(node,
                objectMapper.getTypeFactory().constructCollectionType(List.class, AiModels.ToolCall.class));
    }

    /** 从非流式响应体提取 choices[0].message.content */
    public String extractContent(String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            return content.isMissingNode() || content.isNull() ? "" : content.asText();
        } catch (Exception ex) {
            throw new BizException(ErrorCode.BAD_REQUEST, "解析 AI 响应失败");
        }
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? null : value.asText();
    }

    private boolean isDoneLine(String line) {
        return line != null && line.contains("[DONE]");
    }

    /** 把 WebClient / 模型返回的错误转成用户可读的中文消息 */
    private Throwable translateError(Throwable ex) {
        if (ex instanceof WebClientResponseException wre) {
            String msg = extractErrorMessage(wre.getResponseBodyAsString());
            return new BizException(ErrorCode.BAD_REQUEST,
                    msg != null ? msg : "AI 服务调用失败，请检查服务商配置");
        }
        String raw = ex.getMessage();
        return new BizException(ErrorCode.BAD_REQUEST,
                (raw != null && !raw.isBlank()) ? raw : "AI 服务调用失败，请重试");
    }

    /** 从模型错误响应体里提取 error.message */
    private String extractErrorMessage(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            JsonNode msg = objectMapper.readTree(body).path("error").path("message");
            return msg.isMissingNode() || msg.isNull() ? null : msg.asText();
        } catch (Exception ex) {
            return null;
        }
    }
}
