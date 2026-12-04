package com.orange.resume.service;

import dev.langchain4j.service.spring.AiService;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@AiService(streamingChatModel = "openAiStreamingChatModel")
public interface AiTlService {
    /** 流式将 PDF 文本解析为简历 JSON */
    SseEmitter pdfToJsonStream(String pdfText);
}