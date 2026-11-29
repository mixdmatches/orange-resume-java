package com.orange.resume.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orange.resume.ai.AiClient;
import com.orange.resume.ai.AiModels;
import com.orange.resume.ai.prompt.AiPrompts;
import com.orange.resume.common.exception.BizException;
import com.orange.resume.common.result.ErrorCode;
import com.orange.resume.pojo.dto.GrammarCheckRequest;
import com.orange.resume.pojo.dto.JobMatchRequest;
import com.orange.resume.pojo.dto.PdfToJsonRequest;
import com.orange.resume.pojo.dto.ResumeScoreRequest;
import com.orange.resume.pojo.dto.SelfIntroRequest;
import com.orange.resume.pojo.dto.TestConnectionRequest;
import com.orange.resume.pojo.vo.GrammarCheckResultVO;
import com.orange.resume.pojo.vo.GrammarIssueVO;
import com.orange.resume.pojo.vo.JobMatchPointVO;
import com.orange.resume.pojo.vo.JobMatchResultVO;
import com.orange.resume.pojo.vo.ResumeScoreResultVO;
import com.orange.resume.pojo.vo.ScoreDimensionVO;
import com.orange.resume.pojo.vo.SelfIntroResultVO;
import com.orange.resume.service.AiConfigService;
import com.orange.resume.service.AiService;
import com.orange.resume.utils.PromptTemplate;
import com.orange.resume.utils.SseHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * AI 代理业务实现：用 AiClient 直连模型，结构化结果手动解析 + 缺省兜底（复刻 Zod catch/default）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiServiceImpl implements AiService {

    private final AiClient aiClient;
    private final AiConfigService aiConfigService;
    private final ObjectMapper objectMapper;
    private final SseHelper sseHelper;

    @Override
    public Map<String, Boolean> testConnection(Integer userId, TestConnectionRequest dto) {
        var cred = aiConfigService.resolveCredentials(userId, dto.providerId());
        var messages = List.of(
                new AiModels.ChatMsg("system", AiPrompts.CONNECTION_TEST_SYSTEM),
                new AiModels.ChatMsg("user", "ping")
        );
        var req = new AiModels.ChatRequest(null, messages, null, null, 1, null, null);
        aiClient.chat(cred, req);
        return Map.of("success", true);
    }

    @Override
    public GrammarCheckResultVO checkGrammar(Integer userId, GrammarCheckRequest dto) {
        var cred = aiConfigService.resolveCredentials(userId, null);
        var messages = List.of(
                new AiModels.ChatMsg("system", AiPrompts.CHECK_GRAMMAR_SYSTEM),
                new AiModels.ChatMsg("user", PromptTemplate.render(AiPrompts.CHECK_GRAMMAR_HUMAN,
                        Map.of("resumeText", dto.resumeText())))
        );
        String json = aiClient.chatJson(cred, textRequest(messages));
        return parseGrammar(json);
    }

    @Override
    public ResumeScoreResultVO scoreResume(Integer userId, ResumeScoreRequest dto) {
        var cred = aiConfigService.resolveCredentials(userId, null);
        var messages = List.of(
                new AiModels.ChatMsg("system", AiPrompts.SCORE_RESUME_SYSTEM),
                new AiModels.ChatMsg("user", PromptTemplate.render(AiPrompts.SCORE_RESUME_HUMAN,
                        Map.of("resumeText", dto.resumeText())))
        );
        String json = aiClient.chatJson(cred, textRequest(messages));
        return parseScore(json);
    }

    @Override
    public JobMatchResultVO analyzeJobMatch(Integer userId, JobMatchRequest dto) {
        var cred = aiConfigService.resolveCredentials(userId, null);
        var messages = List.of(
                new AiModels.ChatMsg("system", AiPrompts.JOB_MATCH_SYSTEM),
                new AiModels.ChatMsg("user", PromptTemplate.render(AiPrompts.JOB_MATCH_HUMAN,
                        Map.of("resumeText", dto.resumeText(), "jobDescription", dto.jobDescription())))
        );
        String json = aiClient.chatJson(cred, textRequest(messages));
        return parseJobMatch(json);
    }

    @Override
    public SelfIntroResultVO selfIntro(Integer userId, SelfIntroRequest dto) {
        var cred = aiConfigService.resolveCredentials(userId, null);
        var opts = dto.options();
        int duration = opts.duration() == null ? 1 : opts.duration();
        int wordCount = duration * 220;
        var systemVars = Map.<String, Object>of(
                "scene", opts.scene() == null ? "面试" : opts.scene(),
                "duration", duration,
                "wordCount", wordCount,
                "tone", opts.tone() == null ? "自信专业" : opts.tone()
        );
        var messages = List.of(
                new AiModels.ChatMsg("system", PromptTemplate.render(AiPrompts.SELF_INTRO_SYSTEM, systemVars)),
                new AiModels.ChatMsg("user", PromptTemplate.render(AiPrompts.SELF_INTRO_HUMAN,
                        Map.of("resumeText", dto.resumeText())))
        );
        var req = new AiModels.ChatRequest(null, messages, null, null, 2000, null, null);
        return new SelfIntroResultVO(aiClient.chat(cred, req));
    }

    @Override
    public SseEmitter pdfToJsonStream(Integer userId, PdfToJsonRequest dto) {
        var cred = aiConfigService.resolveCredentials(userId, null);
        SseEmitter emitter = sseHelper.create();
        sseHelper.execute(() -> {
            try {
                var messages = List.of(
                        new AiModels.ChatMsg("system", PromptTemplate.render(AiPrompts.PDF_TO_JSON_SYSTEM,
                                Map.of("globalConfiguration", AiPrompts.INITIAL_GLOBAL_CONFIGURATION_JSON))),
                        new AiModels.ChatMsg("user", PromptTemplate.render(AiPrompts.PDF_TO_JSON_HUMAN,
                                Map.of("pdfText", dto.pdfText())))
                );
                var req = new AiModels.ChatRequest(null, messages, null, null, null,
                        AiModels.ResponseFormat.JSON_OBJECT, null);
                aiClient.stream(cred, req).subscribe(
                        token -> {
                            if (token.done()) {
                                sseHelper.send(emitter, Map.of("done", true));
                            } else if (token.content() != null) {
                                sseHelper.send(emitter, Map.of("content", token.content()));
                            }
                        },
                        err -> sseHelper.sendErrorAndComplete(emitter, Map.of("error", safeMessage(err))),
                        () -> sseHelper.complete(emitter)
                );
            } catch (Exception ex) {
                sseHelper.sendErrorAndComplete(emitter, Map.of("error", safeMessage(ex)));
            }
        });
        return emitter;
    }

    // ===================== 结构化结果解析（复刻 Zod catch/default 兜底） =====================

    private GrammarCheckResultVO parseGrammar(String json) {
        JsonNode root = readJson(json);
        List<GrammarIssueVO> issues = new ArrayList<>();
        JsonNode arr = root.path("issues");
        if (arr.isArray()) {
            for (JsonNode n : arr) {
                issues.add(new GrammarIssueVO(
                        text(n, "section"), text(n, "original"), text(n, "suggestion"),
                        text(n, "reason"), normalizeSeverity(text(n, "severity"))));
            }
        }
        return new GrammarCheckResultVO(issues);
    }

    private ResumeScoreResultVO parseScore(String json) {
        JsonNode root = readJson(json);
        int totalScore = root.path("totalScore").asInt(0);
        String grade = text(root, "grade");
        if (grade == null || grade.isBlank()) {
            grade = scoreToGrade(totalScore);
        }
        List<ScoreDimensionVO> dimensions = new ArrayList<>();
        JsonNode dims = root.path("dimensions");
        if (dims.isArray()) {
            for (JsonNode d : dims) {
                dimensions.add(new ScoreDimensionVO(text(d, "name"), d.path("score").asInt(0), text(d, "comment")));
            }
        }
        return new ResumeScoreResultVO(
                totalScore, grade, dimensions,
                text(root, "overallComment"),
                toStringList(root.path("top3Issues")),
                toStringList(root.path("top3Highlights")));
    }

    private JobMatchResultVO parseJobMatch(String json) {
        JsonNode root = readJson(json);
        return new JobMatchResultVO(
                root.path("matchScore").asInt(0),
                toStringList(root.path("matchedSkills")),
                toStringList(root.path("missingSkills")),
                toPointList(root.path("highlights")),
                toPointList(root.path("weaknesses")),
                toStringList(root.path("suggestions")));
    }

    // ===================== 解析辅助 =====================

    private JsonNode readJson(String json) {
        try {
            return objectMapper.readTree(json);
        } catch (Exception ex) {
            throw new BizException(ErrorCode.BAD_REQUEST, "AI 返回的结果格式不正确");
        }
    }

    /** 取字符串字段，缺省返回空串（对齐 Zod string catch ''） */
    private String text(JsonNode node, String field) {
        JsonNode v = node.path(field);
        return v.isMissingNode() || v.isNull() ? "" : v.asText();
    }

    private List<String> toStringList(JsonNode node) {
        List<String> list = new ArrayList<>();
        if (node.isArray()) {
            for (JsonNode item : node) {
                if (!item.isNull()) {
                    list.add(item.asText());
                }
            }
        }
        return list;
    }

    private List<JobMatchPointVO> toPointList(JsonNode node) {
        List<JobMatchPointVO> list = new ArrayList<>();
        if (node.isArray()) {
            for (JsonNode item : node) {
                list.add(new JobMatchPointVO(text(item, "section"), text(item, "point")));
            }
        }
        return list;
    }

    private String normalizeSeverity(String severity) {
        return "error".equalsIgnoreCase(severity) ? "error" : "warning";
    }

    private String scoreToGrade(int score) {
        if (score >= 90) return "S";
        if (score >= 80) return "A";
        if (score >= 70) return "B";
        if (score >= 60) return "C";
        return "D";
    }

    private String safeMessage(Throwable ex) {
        String msg = ex.getMessage();
        return (msg != null && !msg.isBlank()) ? msg : "AI 服务调用失败";
    }

    /** 构造仅含 messages 的 ChatRequest（model/stream 由 AiClient 注入） */
    private AiModels.ChatRequest textRequest(List<AiModels.ChatMsg> messages) {
        return new AiModels.ChatRequest(null, messages, null, null, null, null, null);
    }
}
