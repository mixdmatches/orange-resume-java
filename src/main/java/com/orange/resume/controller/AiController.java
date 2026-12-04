package com.orange.resume.controller;

import com.orange.resume.service.AiTlService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Tag(name = "AI 代理")
@Validated
@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiTlService aiTlService;

    @Operation(summary = "流式解析 PDF 文本为简历 JSON")
    @PostMapping(value = "/pdf-to-json/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter pdfToJsonStream(@NotBlank(message = "PDF 文本不能为空") @RequestBody String pdfText) {
        return aiTlService.pdfToJsonStream(pdfText);
    }
}