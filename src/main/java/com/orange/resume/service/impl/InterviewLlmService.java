package com.orange.resume.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orange.resume.ai.interview.InterviewAiService;
import com.orange.resume.ai.interview.InterviewPlanAiService;
import com.orange.resume.ai.interview.InterviewQuestionAiService;
import com.orange.resume.ai.interview.memory.InterviewChatMemoryStore;
import com.orange.resume.ai.interview.model.InterviewFinalResult;
import com.orange.resume.ai.interview.model.InterviewPlan;
import com.orange.resume.pojo.entity.InterviewSession;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.model.output.TokenUsage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class InterviewLlmService {

    private final InterviewAiService aiService;
    private final InterviewPlanAiService planAiService;
    private final InterviewQuestionAiService questionAiService;
    private final InterviewChatMemoryStore memoryStore;
    private final ObjectMapper objectMapper;

    /** 一道题的问答历史 */
    public record HistoryItem(int round, String question, String answer) {
    }

    /** 评分维度 */
    public record ScoreDimension(String name, int score, String comment) {
    }

    /** 综合评分详情：综合得分 + 各维度评分与点评 */
    public record ScoreDetail(int overallScore, List<ScoreDimension> dimensions) {
    }

    /** 总结结果（含本次调用 token 用量） */
    public record SummaryResult(ScoreDetail scoreDetail, String summaryText, TokenUsage tokenUsage) {
    }

    /** 计划结果（含 token 用量） */
    public record PlanResult(Map<String, Object> planMap, List<String> dimensionNames, TokenUsage tokenUsage) {
    }

    /**
     * 生成面试考察计划（大纲），非流式。失败抛出异常交由上层处理。
     *
     * <p>planMap 用于落库 interview_session.plan（JSON），dimensionNames 是维度名称列表，
     * 供后续逐轮标记覆盖维度。
     */
    public PlanResult generatePlan(InterviewSession session) {
        String jobHint = jobHint(session.getJobTitle());
        String jdHint = jdHint(session, "制定考察计划时需参考岗位要求");
        Response<InterviewPlan> resp = planAiService.generatePlan(
                jobHint, jdHint, session.getQuestionCount(),
                nvl(session.getDifficulty()), nvl(session.getResumeText()));

        InterviewPlan plan = resp.content();
        List<String> dimensionNames = new ArrayList<>();
        List<Map<String, Object>> dimensions = new ArrayList<>();
        if (plan != null && plan.dimensions() != null) {
            for (InterviewPlan.Dimension d : plan.dimensions()) {
                if (d == null || d.name() == null || d.name().isBlank()) {
                    continue;
                }
                dimensionNames.add(d.name().trim());
                String dimDifficulty = d.difficulty() == null || d.difficulty().isBlank() ? "medium" : d.difficulty();
                dimensions.add(Map.of(
                        "name", d.name().trim(),
                        "knowledgePoints", d.knowledgePoints() == null ? List.of() : d.knowledgePoints(),
                        "difficulty", dimDifficulty));
            }
        }
        Map<String, Object> planMap = Map.of("dimensions", dimensions);
        return new PlanResult(planMap, dimensionNames, resp.tokenUsage());
    }

    /**
     * 流式出题：返回题目内容增量（思考过程走 PartialThinking 事件，不会混入本流）。
     *
     * <p>简历与历史问答均由 InterviewChatMemoryStore 还原为多轮对话消息，
     * 此处只需给出本轮的触发指令，不再重复携带简历与历史文本。
     *
     * <p>考察计划（大纲）与已覆盖维度以 {@code planHint} 形式注入系统提示词，
     * 指导模型从计划中挑选下一未覆盖维度出题。
     *
     * <p>调用方传入 {@code usageRef} 用于接收本次出题的 token 用量：流结束后
     * （{@code toIterable()} 遍历完成）即可从其中读取，落库用于成本观测。
     */
    public Flux<String> streamQuestion(InterviewSession session, int roundIndex,
                                       String planHint, AtomicReference<TokenUsage> usageRef) {
        String memoryId = String.valueOf(session.getSessionId());
        String jobHint = jobHint(session.getJobTitle());
        String jdHint = jdHint(session, "出题时需紧扣岗位要求考察候选人匹配度");
        String difficulty = nvl(session.getDifficulty());
        String difficultyHint = difficultyHint(session.getDifficulty());

        // 每轮出题前清空系统提示词缓存，避免上一轮的系统消息残留叠加
        memoryStore.reset(memoryId);
        String roundInput = roundIndex <= 1 ? "现在开始面试，请提出第 1 个问题。" : "请提出第 " + roundIndex + " 个问题。";
        dev.langchain4j.service.TokenStream stream = questionAiService.askQuestion(
                memoryId, jobHint, jdHint, session.getQuestionCount(),
                difficulty, difficultyHint, roundIndex, planHint, roundInput);
        return Flux.create(sink -> stream
                .onPartialResponse(sink::next)
                .onCompleteResponse(response -> {
                    if (usageRef != null) {
                        usageRef.set(response.tokenUsage());
                    }
                    sink.complete();
                })
                .onError(sink::error)
                .start());
    }

    /**
     * 生成面试综合评价报告（一次调用），非流式。
     *
     * <p>只输出总评：综合得分、各维度评分与点评、一段面向候选人的成长反馈，
     * 不做逐题评价。失败抛异常交由上层推 error 事件；token 用量随结果返回供上层落库观测。
     */
    public SummaryResult generateFinal(InterviewSession session, List<HistoryItem> qaList) {
        String jobHint = jobHint(session.getJobTitle());
        String jdHint = jdHint(session, "综合评价时需参考候选人整体表现与岗位要求的匹配度");
        String allQaText = qaList.stream()
                .map(q -> "--- 第 " + q.round() + " 题 ---\n问题：" + q.question() + "\n候选人回答：" + q.answer())
                .collect(Collectors.joining("\n\n"));

        Response<InterviewFinalResult> resp =
                aiService.generateFinal(jobHint, jdHint, nvl(session.getDifficulty()), allQaText);

        InterviewFinalResult raw = resp.content();
        ScoreDetail detail = normalizeScoreDetail(raw);
        String summaryText = summaryTextOrFallback(raw == null ? null : raw.summaryText(), detail);
        return new SummaryResult(detail, summaryText, resp.tokenUsage());
    }

    /** 把评分详情转为可落库的 Map（score_detail 列是 JSON） */
    public Map<String, Object> scoreDetailToMap(ScoreDetail detail) {
        return objectMapper.convertValue(detail, new TypeReference<>() {
        });
    }

    // ===================== 结构化结果归一化 =====================

    private ScoreDetail normalizeScoreDetail(InterviewFinalResult raw) {
        if (raw == null) {
            return defaultScoreDetail();
        }
        List<ScoreDimension> dimensions = new ArrayList<>();
        if (raw.dimensions() != null) {
            for (com.orange.resume.ai.interview.model.ScoreDimension d : raw.dimensions()) {
                if (d == null) {
                    continue;
                }
                dimensions.add(new ScoreDimension(
                        nvlText(d.name(), "综合能力"),
                        clamp(d.score(), 50),
                        nvlText(d.comment(), "暂无评价")));
            }
        }
        if (dimensions.isEmpty()) {
            dimensions = defaultDimensions();
        }
        return new ScoreDetail(clamp(raw.overallScore(), 50), dimensions);
    }

    private ScoreDetail defaultScoreDetail() {
        return new ScoreDetail(50, defaultDimensions());
    }

    private List<ScoreDimension> defaultDimensions() {
        return List.of(
                new ScoreDimension("技术能力", 50, "暂无评价"),
                new ScoreDimension("项目深度", 50, "暂无评价"),
                new ScoreDimension("沟通表达", 50, "暂无评价"),
                new ScoreDimension("问题解决", 50, "暂无评价"));
    }

    private String summaryTextOrFallback(String summaryText, ScoreDetail detail) {
        return (summaryText != null && !summaryText.isBlank()) ? summaryText : buildSummaryText(detail);
    }

    /** 兜底反馈文本：总结生成失败时由结构化评分拼装（面向候选人的成长视角） */
    private String buildSummaryText(ScoreDetail score) {
        StringBuilder sb = new StringBuilder();
        sb.append("本次模拟面试已结束，综合得分 ").append(score.overallScore()).append(" 分。各维度表现如下：\n");
        for (ScoreDimension d : score.dimensions()) {
            sb.append("- **").append(d.name()).append("**（").append(d.score()).append(" 分）：")
                    .append(d.comment()).append("\n");
        }
        sb.append("\n建议结合各维度点评回顾自己的回答，优先补强得分较低的维度，多进行模拟练习以巩固表达与技术深度。");
        return sb.toString();
    }

    // ===================== 辅助 =====================

    private int clamp(Integer value, int fallback) {
        int v = value == null ? fallback : value;
        return Math.max(0, Math.min(100, v));
    }

    private String nvlText(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value;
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
