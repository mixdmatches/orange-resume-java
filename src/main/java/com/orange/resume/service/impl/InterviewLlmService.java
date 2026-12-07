package com.orange.resume.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orange.resume.ai.prompt.AiPrompts;
import com.orange.resume.pojo.entity.InterviewSession;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.request.ResponseFormat;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import dev.langchain4j.model.input.PromptTemplate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class InterviewLlmService {

    private final ChatModel chatModel;
    private final StreamingChatModel streamingChatModel;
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
    public Flux<String> streamQuestion(InterviewSession session, int roundIndex, List<HistoryItem> history) {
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
        Map<String, Object> humanVars = new LinkedHashMap<>();
        humanVars.put("resumeText", nvl(session.getResumeText()));
        if (!isFirst) {
            humanVars.put("roundIndex", roundIndex);
            humanVars.put("historyText", history.stream()
                    .map(h -> "【第 " + h.round() + " 题】" + h.question() + "\n【候选人回答】" + h.answer())
                    .collect(Collectors.joining("\n\n")));
        }

        List<ChatMessage> messages = List.of(
                PromptTemplate.from(isFirst ? AiPrompts.FIRST_QUESTION_SYSTEM : AiPrompts.FOLLOWUP_QUESTION_SYSTEM)
                        .apply(systemVars).toSystemMessage(),
                PromptTemplate.from(isFirst ? AiPrompts.FIRST_QUESTION_HUMAN : AiPrompts.FOLLOWUP_QUESTION_HUMAN)
                        .apply(humanVars).toUserMessage());
        ChatRequest request = ChatRequest.builder().messages(messages).build();
        return Flux.create(sink -> streamingChatModel.chat(request, new StreamingChatResponseHandler() {
            @Override
            public void onPartialResponse(String token) {
                sink.next(token);
            }

            @Override
            public void onCompleteResponse(ChatResponse response) {
                sink.complete();
            }

            @Override
            public void onError(Throwable error) {
                sink.error(error);
            }
        }));
    }

    /** 单题评价（非流式 JSON），失败返回兜底值不阻塞流程 */
    public QuestionEvaluation evaluateAnswer(InterviewSession session, HistoryItem qa, int totalRounds) {
        String jdHint = jdHint(session, "评价时需参考候选人回答与岗位要求的匹配度");
        List<ChatMessage> messages = List.of(
                PromptTemplate.from(AiPrompts.EVALUATE_ANSWER_SYSTEM)
                        .apply(Map.of("roundIndex", qa.round(), "totalRounds", totalRounds, "jdHint", jdHint,
                                "jsonFormat", AiPrompts.EVALUATION_JSON_FORMAT))
                        .toSystemMessage(),
                PromptTemplate.from(AiPrompts.EVALUATE_ANSWER_HUMAN)
                        .apply(Map.of("question", nvl(qa.question()), "userAnswer", nvl(qa.answer())))
                        .toUserMessage());
        try {
            String json = chatJson(messages);
            return parseEvaluation(json);
        } catch (Exception ex) {
            log.warn("[Interview] 评价第 {} 题失败，使用兜底值", qa.round(), ex);
            return fallbackEvaluation();
        }
    }

    /** 综合总结评分（非流式 JSON），失败抛异常交由上层推 error 事件 */
    public SummaryResult generateSummary(InterviewSession session, List<HistoryItem> qaList) {
        String jobHint = jobHint(session.getJobTitle());
        String jdHint = jdHint(session, "总结时需参考候选人整体表现与岗位要求的匹配度");
        String allQaText = qaList.stream()
                .map(q -> "--- 第 " + q.round() + " 题 ---\n问题：" + q.question() + "\n候选人回答：" + q.answer())
                .collect(Collectors.joining("\n\n"));
        List<ChatMessage> messages = List.of(
                PromptTemplate.from(AiPrompts.GENERATE_SUMMARY_SYSTEM)
                        .apply(Map.of("jobHint", jobHint, "jdHint", jdHint, "jsonFormat", AiPrompts.SUMMARY_JSON_FORMAT))
                        .toSystemMessage(),
                PromptTemplate.from(AiPrompts.GENERATE_SUMMARY_HUMAN)
                        .apply(Map.of("difficulty", nvl(session.getDifficulty()), "allQaText", allQaText))
                        .toUserMessage());
        String json = chatJson(messages);
        JsonNode root = readTree(json);
        ScoreDetail detail = parseScoreDetail(root);
        String summaryText = summaryTextOrFallback(root, detail);
        return new SummaryResult(detail, summaryText);
    }

    /** 非流式 JSON 调用：请求模型返回 json_object 并取文本内容 */
    private String chatJson(List<ChatMessage> messages) {
        ChatRequest request = ChatRequest.builder()
                .messages(messages)
                .responseFormat(ResponseFormat.JSON)
                .build();
        return chatModel.chat(request).aiMessage().text();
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