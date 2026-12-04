package com.orange.resume.service.impl;

import com.orange.resume.ai.prompt.AiPrompts;
import com.orange.resume.config.AiModelProperties;
import com.orange.resume.service.AiTlService;
import com.orange.resume.utils.PromptTemplate;
import com.orange.resume.utils.SseHelper;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.request.ResponseFormat;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiServiceImpl implements AiTlService {

    private final AiModelProperties aiModelProperties;
    private final SseHelper sseHelper;

    @Override
    public SseEmitter pdfToJsonStream(String pdfText) {
        SseEmitter emitter = sseHelper.create();
        sseHelper.execute(() -> {
            try {
                ChatRequest request = ChatRequest.builder()
                        .messages(List.of(
                                SystemMessage.from(PromptTemplate.render(AiPrompts.PDF_TO_JSON_SYSTEM,
                                        Map.of("globalConfiguration", AiPrompts.INITIAL_GLOBAL_CONFIGURATION_JSON))),
                                UserMessage.from(PromptTemplate.render(AiPrompts.PDF_TO_JSON_HUMAN,
                                        Map.of("pdfText", pdfText)))))
                        .build();
                buildStreamingChatModel().chat(request, new StreamingChatResponseHandler() {
                    @Override
                    public void onPartialResponse(String token) {
                        sseHelper.send(emitter, Map.of("content", token));
                    }

                    @Override
                    public void onCompleteResponse(ChatResponse response) {
                        sseHelper.send(emitter, Map.of("done", true));
                        sseHelper.complete(emitter);
                    }

                    @Override
                    public void onError(Throwable error) {
                        sseHelper.sendErrorAndComplete(emitter, Map.of("error", safeMessage(error)));
                    }
                });
            } catch (Exception ex) {
                sseHelper.sendErrorAndComplete(emitter, Map.of("error", safeMessage(ex)));
            }
        });
        return emitter;
    }

    /** 构建 OpenAI 兼容协议的 StreamingChatModel（用于 SSE 流式输出） */
    private StreamingChatModel buildStreamingChatModel() {
        return OpenAiStreamingChatModel.builder()
                .apiKey(aiModelProperties.apiKey())
                .baseUrl(aiModelProperties.baseUrl())
                .modelName(aiModelProperties.modelName())
                .responseFormat(ResponseFormat.JSON)
                .build();
    }

    private String safeMessage(Throwable ex) {
        String msg = ex.getMessage();
        return (msg != null && !msg.isBlank()) ? msg : "AI 服务调用失败";
    }
}