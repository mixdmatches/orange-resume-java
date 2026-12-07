package com.orange.resume.service;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface AiTlService {
    /** 流式将 PDF 文本解析为简历 JSON */
    SseEmitter pdfToJsonStream(String pdfText);
}