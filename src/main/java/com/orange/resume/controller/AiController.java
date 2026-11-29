package com.orange.resume.controller;

import com.orange.resume.pojo.dto.GrammarCheckRequest;
import com.orange.resume.pojo.dto.JobMatchRequest;
import com.orange.resume.pojo.dto.PdfToJsonRequest;
import com.orange.resume.pojo.dto.ResumeScoreRequest;
import com.orange.resume.pojo.dto.SelfIntroRequest;
import com.orange.resume.pojo.dto.TestConnectionRequest;
import com.orange.resume.pojo.vo.GrammarCheckResultVO;
import com.orange.resume.pojo.vo.JobMatchResultVO;
import com.orange.resume.pojo.vo.ResumeScoreResultVO;
import com.orange.resume.pojo.vo.SelfIntroResultVO;
import com.orange.resume.security.LoginUser;
import com.orange.resume.service.AiService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

@Tag(name = "AI 代理")
@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiService aiService;

    @Operation(summary = "测试 AI 服务商连接")
    @PostMapping("/test-connection")
    public Map<String, Boolean> testConnection(@AuthenticationPrincipal LoginUser loginUser,
                                               @Valid @RequestBody TestConnectionRequest dto) {
        return aiService.testConnection(loginUser.userId(), dto);
    }

    @Operation(summary = "语法纠错")
    @PostMapping("/grammar-check")
    public GrammarCheckResultVO grammarCheck(@AuthenticationPrincipal LoginUser loginUser,
                                             @Valid @RequestBody GrammarCheckRequest dto) {
        return aiService.checkGrammar(loginUser.userId(), dto);
    }

    @Operation(summary = "简历质量评分")
    @PostMapping("/resume-score")
    public ResumeScoreResultVO resumeScore(@AuthenticationPrincipal LoginUser loginUser,
                                           @Valid @RequestBody ResumeScoreRequest dto) {
        return aiService.scoreResume(loginUser.userId(), dto);
    }

    @Operation(summary = "简历与 JD 匹配度分析")
    @PostMapping("/job-match")
    public JobMatchResultVO jobMatch(@AuthenticationPrincipal LoginUser loginUser,
                                     @Valid @RequestBody JobMatchRequest dto) {
        return aiService.analyzeJobMatch(loginUser.userId(), dto);
    }

    @Operation(summary = "一键生成自我介绍")
    @PostMapping("/self-intro")
    public SelfIntroResultVO selfIntro(@AuthenticationPrincipal LoginUser loginUser,
                                       @Valid @RequestBody SelfIntroRequest dto) {
        return aiService.selfIntro(loginUser.userId(), dto);
    }

    @Operation(summary = "流式解析 PDF 文本为简历 JSON")
    @PostMapping(value = "/pdf-to-json/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter pdfToJsonStream(@AuthenticationPrincipal LoginUser loginUser,
                                      @Valid @RequestBody PdfToJsonRequest dto) {
        return aiService.pdfToJsonStream(loginUser.userId(), dto);
    }
}
