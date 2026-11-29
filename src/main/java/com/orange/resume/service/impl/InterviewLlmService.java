package com.orange.resume.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orange.resume.ai.AiClient;
import com.orange.resume.ai.AiModels;
import com.orange.resume.ai.prompt.AiPrompts;
import com.orange.resume.pojo.entity.InterviewSession;
import com.orange.resume.pojo.vo.AiCredentialsVO;
import com.orange.resume.utils.PromptTemplate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 面试 LLM 调用封装：流式出题 / 单题评价 / 综合总结，结构化结果手动兜底（复刻 Zod catch/default）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InterviewLlmService {

    private final AiClient aiClient;
    private final ObjectMapper objectMapper;

    /** 一道题的问答历史 */
    public record HistoryItem(int round, String question, String answer) {
    }

    /** 单题评价结果 */
    public record QuestionEvaluation(int score, List<String> strengths, List<String> weaknesses,
                                     String feedback, List<String> suggestions) {
    }

    /** 评分维度 */
    public record ScoreDimension(String name, int score, String comment) {
    }

    /** 综合评分详情 */
    public record ScoreDetail(int overallScore, List<ScoreDimension> dimensions,
                              List<String> strengths, List<String> weaknesses,
                              List<String> suggestions, String finalVerdict) {
    }

    /** 总结结果 */
    public record SummaryResult(ScoreDetail scoreDetail, String summaryText) {
    }

    /** 流式出题：返回题目内容增量（忽略 reasoning，面试题不展示思考过程） */
    public Flux<String> streamQuestion(AiCredentialsVO cred, InterviewSession session,
                                       int roundIndex, List<HistoryItem> history) {
        boolean isFirst = history.isEmpty();
        String jobHint = jobHint(session.getJobTitle());
        String jdHint = jdHint(session, "出题时需紧扣岗位要求考察候选人匹配度");
        String difficultyHint = difficultyHint(session.getDifficulty());
        String difficulty = nvl(session.getDifficulty());

        Map<String, Object> systemVars = new LinkedHashMap<>();
        systemVars.put("jobHint", jobHint);
        systemVars.put("jdHint", jdHint);
        systemVars.put("totalRounds", session.getQuestionCount());
        systemVars.put("difficulty", difficulty);
        systemVars.put("difficultyHint", difficultyHint);
        if (!isFirst) {
            systemVars.put("roundIndex", roundIndex);
            systemVars.put("historyLength", history.size());
        }
        String system = PromptTemplate.render(
                isFirst ? AiPrompts.FIRST_QUESTION_SYSTEM : AiPrompts.FOLLOWUP_QUESTION_SYSTEM, systemVars);

        Map<String, Object> humanVars = new LinkedHashMap<>();
        humanVars.put("resumeText", nvl(session.getResumeText()));
        if (!isFirst) {
            humanVars.put("roundIndex", roundIndex);
            humanVars.put("historyText", history.stream()
                    .map(h -> "【第 " + h.round() + " 题】" + h.question() + "\n【候选人回答】" + h.answer())
                    .collect(Collectors.joining("\n\n")));
        }
        String human = PromptTemplate.render(
                isFirst ? AiPrompts.FIRST_QUESTION_HUMAN : AiPrompts.FOLLOWUP_QUESTION_HUMAN, humanVars);

        var messages = List.of(new AiModels.ChatMsg("system", system), new AiModels.ChatMsg("user", human));
        var req = new AiModels.ChatRequest(null, messages, null, null, null, null, null);
        return aiClient.stream(cred, req)
                .filter(t -> !t.done() && t.content() != null)
                .map(AiModels.StreamToken::content);
    }

    /** 单题评价（非流式 JSON），失败返回兜底值不阻塞流程 */
    public QuestionEvaluation evaluateAnswer(AiCredentialsVO cred, InterviewSession session,
                                             HistoryItem qa, int totalRounds) {
        String jdHint = jdHint(session, "评价时需参考候选人回答与岗位要求的匹配度");
        var messages = List.of(
                new AiModels.ChatMsg("system", PromptTemplate.render(AiPrompts.EVALUATE_ANSWER_SYSTEM,
                        Map.of("roundIndex", qa.round(), "totalRounds", totalRounds, "jdHint", jdHint,
                                "jsonFormat", AiPrompts.EVALUATION_JSON_FORMAT))),
                new AiModels.ChatMsg("user", PromptTemplate.render(AiPrompts.EVALUATE_ANSWER_HUMAN,
                        Map.of("question", nvl(qa.question()), "userAnswer", nvl(qa.answer())))));
        try {
            String json = aiClient.chatJson(cred, new AiModels.ChatRequest(null, messages, null, null, null, null, null));
            return parseEvaluation(json);
        } catch (Exception ex) {
            log.warn("[Interview] 评价第 {} 题失败，使用兜底值", qa.round(), ex);
            return fallbackEvaluation();
        }
    }

    /** 综合总结评分（非流式 JSON），失败抛异常交由上层推 error 事件 */
    public SummaryResult generateSummary(AiCredentialsVO cred, InterviewSession session, List<HistoryItem> qaList) {
        String jobHint = jobHint(session.getJobTitle());
        String jdHint = jdHint(session, "总结时需参考候选人整体表现与岗位要求的匹配度");
        String allQaText = qaList.stream()
                .map(q -> "--- 第 " + q.round() + " 题 ---\n问题：" + q.question() + "\n候选人回答：" + q.answer())
                .collect(Collectors.joining("\n\n"));
        var messages = List.of(
                new AiModels.ChatMsg("system", PromptTemplate.render(AiPrompts.GENERATE_SUMMARY_SYSTEM,
                        Map.of("jobHint", jobHint, "jdHint", jdHint, "jsonFormat", AiPrompts.SUMMARY_JSON_FORMAT))),
                new AiModels.ChatMsg("user", PromptTemplate.render(AiPrompts.GENERATE_SUMMARY_HUMAN,
                        Map.of("difficulty", nvl(session.getDifficulty()), "allQaText", allQaText))));
        String json = aiClient.chatJson(cred, new AiModels.ChatRequest(null, messages, null, null, null, null, null));
        JsonNode root = readTree(json);
        ScoreDetail detail = parseScoreDetail(root);
        String summaryText = summaryTextOrFallback(root, detail);
        return new SummaryResult(detail, summaryText);
    }

    // ===================== 结构化解析 =====================

    private QuestionEvaluation parseEvaluation(String json) {
        JsonNode root = readTree(json);
        return new QuestionEvaluation(
                clamp(root.path("score").asInt(50), 0, 100),
                strList(root.path("strengths"), 3, List.of("回答态度认真")),
                strList(root.path("weaknesses"), 3, List.of("回答可进一步深化")),
                text(root, "feedback", "该问题的回答基本符合预期，建议在细节上进一步完善。"),
                strList(root.path("suggestions"), 3, List.of("建议多结合具体项目经验展开回答")));
    }

    private QuestionEvaluation fallbackEvaluation() {
        return new QuestionEvaluation(50,
                List.of("回答态度认真"), List.of("评价生成失败，请重试"),
                "评价生成失败，请稍后重试。", List.of("建议稍后重新参加该题评价"));
    }

    private ScoreDetail parseScoreDetail(JsonNode root) {
        List<ScoreDimension> dimensions;
        JsonNode dims = root.path("dimensions");
        if (dims.isArray() && dims.size() > 0) {
            dimensions = new ArrayList<>();
            for (JsonNode d : dims) {
                dimensions.add(new ScoreDimension(
                        text(d, "name", "综合能力"),
                        clamp(d.path("score").asInt(50), 0, 100),
                        text(d, "comment", "暂无评价")));
            }
        } else {
            dimensions = List.of(
                    new ScoreDimension("技术能力", 50, "暂无评价"),
                    new ScoreDimension("项目深度", 50, "暂无评价"),
                    new ScoreDimension("沟通表达", 50, "暂无评价"),
                    new ScoreDimension("问题解决", 50, "暂无评价"));
        }
        return new ScoreDetail(
                clamp(root.path("overallScore").asInt(50), 0, 100),
                dimensions,
                strList(root.path("strengths"), 3, List.of("候选人态度积极")),
                strList(root.path("weaknesses"), 3, List.of("部分问题回答不够深入")),
                strList(root.path("suggestions"), 5, List.of("建议多做模拟面试练习")),
                text(root, "finalVerdict", "暂不推荐"));
    }

    private String summaryTextOrFallback(JsonNode root, ScoreDetail detail) {
        String s = text(root, "summaryText", null);
        return (s != null && !s.isBlank()) ? s : buildSummaryText(detail);
    }

    /** 兜底总结文本：由结构化评分拼装 Markdown（对齐原 TS buildSummaryText） */
    private String buildSummaryText(ScoreDetail score) {
        List<String> lines = new ArrayList<>();
        lines.add("**整体印象**：本次面试综合得分 " + score.overallScore() + " 分，" + score.finalVerdict() + "。");
        lines.add("");
        lines.add("**优势亮点**：");
        score.strengths().forEach(s -> lines.add("- " + s));
        lines.add("");
        lines.add("**待改进点**：");
        score.weaknesses().forEach(w -> lines.add("- " + w));
        lines.add("");
        lines.add("**改进建议**：");
        score.suggestions().forEach(s -> lines.add("- " + s));
        return String.join("\n", lines);
    }

    /** 把评分详情转为可落库的 Map（score_detail 列是 JSON） */
    public Map<String, Object> scoreDetailToMap(ScoreDetail detail) {
        return objectMapper.convertValue(detail, new TypeReference<>() {
        });
    }

    // ===================== 辅助 =====================

    private JsonNode readTree(String json) {
        try {
            return objectMapper.readTree(json == null || json.isBlank() ? "{}" : json);
        } catch (Exception ex) {
            throw new IllegalArgumentException("AI 返回的结果格式不正确", ex);
        }
    }

    private String text(JsonNode node, String field, String fallback) {
        JsonNode v = node.path(field);
        return (v.isMissingNode() || v.isNull()) ? fallback : v.asText();
    }

    private List<String> strList(JsonNode node, int max, List<String> fallback) {
        if (!node.isArray() || node.size() == 0) return fallback;
        List<String> list = new ArrayList<>();
        for (JsonNode item : node) {
            if (!item.isNull()) list.add(item.asText());
            if (list.size() >= max) break;
        }
        return list.isEmpty() ? fallback : list;
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private String jobHint(String jobTitle) {
        return (jobTitle == null || jobTitle.isBlank()) ? "" : "，面向岗位「" + jobTitle + "」";
    }

    private String jdHint(InterviewSession session, String suffix) {
        String jd = session.getJobDescription();
        return (jd == null || jd.isBlank()) ? "" : "\n\n**岗位描述**（" + suffix + "）：\n" + jd;
    }

    private String difficultyHint(String difficulty) {
        return switch (difficulty == null ? "" : difficulty) {
            case "easy" -> "基础概念与直接经验";
            case "hard" -> "架构决策与底层原理";
            default -> "项目经验与实现原理";
        };
    }

    private String nvl(String value) {
        return value == null ? "" : value;
    }
}
