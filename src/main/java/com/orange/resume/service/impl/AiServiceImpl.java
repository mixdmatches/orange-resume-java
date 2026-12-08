package com.orange.resume.service.impl;

import com.orange.resume.common.constant.ResumeDefaults;
import com.orange.resume.service.AiTlService;
import com.orange.resume.utils.SseHelper;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.request.ResponseFormat;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import dev.langchain4j.model.input.PromptTemplate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiServiceImpl implements AiTlService {

    /** PDF 解析的 system 提示词模板（变量：globalConfiguration） */
    private static final String PDF_SYSTEM_PROMPT = "prompts/resume/pdf-to-json-system.txt";

    /** PDF 解析的 user 提示词模板（变量：pdfText） */
    private static final String PDF_USER_PROMPT = "prompts/resume/pdf-to-json-user.txt";

    private final StreamingChatModel streamingChatModel;
    private final SseHelper sseHelper;

    @Override
    public SseEmitter pdfToJsonStream(String pdfText) {
        SseEmitter emitter = sseHelper.create();
        sseHelper.execute(() -> {
            try {
                ChatRequest request = ChatRequest.builder()
                        .messages(List.of(
                                PromptTemplate.from(loadPrompt(PDF_SYSTEM_PROMPT))
                                        .apply(Map.of("globalConfiguration", ResumeDefaults.INITIAL_GLOBAL_CONFIGURATION_JSON))
                                        .toSystemMessage(),
                                PromptTemplate.from(loadPrompt(PDF_USER_PROMPT))
                                        .apply(Map.of("pdfText", pdfText))
                                        .toUserMessage()))
                        .responseFormat(ResponseFormat.JSON)
                        .build();
                streamingChatModel.chat(request, new StreamingChatResponseHandler() {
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

    private String safeMessage(Throwable ex) {
        String msg = ex.getMessage();
        return (msg != null && !msg.isBlank()) ? msg : "AI 服务调用失败";
    }

    /** 读取 classpath 下的提示词模板；资源缺失属于部署问题，直接抛出由上层转成错误帧 */
    private String loadPrompt(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("提示词资源读取失败：" + path, ex);
        }
    }
}