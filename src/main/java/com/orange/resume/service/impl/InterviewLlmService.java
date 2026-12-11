package com.orange.resume.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orange.resume.ai.interview.InterviewAiService;
import com.orange.resume.ai.interview.InterviewQuestionAiService;
import com.orange.resume.ai.interview.memory.InterviewChatMemoryStore;
import com.orange.resume.ai.interview.model.InterviewFinalResult;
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
    private final InterviewQuestionAiService questionAiService;
    private final InterviewChatMemoryStore memoryStore;
    private final ObjectMapper objectMapper;

    /** 一道题的问答历史 */
    public record HistoryItem(int round, String question, String answer) {
    }

    /** 单题评价结果 */
    public record QuestionEvaluation(int round, int score, List<String> strengths, List<String> weaknesses,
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

    /** 总结结果（含逐题评价与本次调用 token 用量） */
    public record SummaryResult(ScoreDetail scoreDetail, String summaryText,
                                List<QuestionEvaluation> evaluations, TokenUsage tokenUsage) {
    }

    /**
     * 流式出题：返回题目内容增量（思考过程走 PartialThinking 事件，不会混入本流）。
     *
     * <p>简历与历史问答均由 InterviewChatMemoryStore 还原为多轮对话消息，
     * 此处只需给出本轮的触发指令，不再重复携带简历与历史文本。
     *
     * <p>调用方传入 {@code usageRef} 用于接收本次出题的 token 用量：流结束后
     * （{@code toIterable()} 遍历完成）即可从其中读取，落库用于成本观测。
     */
    public Flux<String> streamQuestion(InterviewSession session, int roundIndex,
                                       AtomicReference<TokenUsage> usageRef) {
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
                difficulty, difficultyHint, roundIndex, roundInput);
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
     * 生成面试最终结果（综合总结 + 逐题评价，一次调用），非流式。
     *
     * <p>失败抛异常交由上层推 error 事件；token 用量随结果返回供上层落库观测。
     */
    public SummaryResult generateFinal(InterviewSession session, List<HistoryItem> qaList) {
        String jobHint = jobHint(session.getJobTitle());
        String jdHint = jdHint(session, "总结与评价时需参考候选人整体表现与岗位要求的匹配度");
        String allQaText = qaList.stream()
                .map(q -> "--- 第 " + q.round() + " 题 ---\n问题：" + q.question() + "\n候选人回答：" + q.answer())
                .collect(Collectors.joining("\n\n"));

        Response<InterviewFinalResult> resp =
                aiService.generateFinal(jobHint, jdHint, nvl(session.getDifficulty()), allQaText);

        InterviewFinalResult raw = resp.content();
        ScoreDetail detail = normalizeScoreDetail(raw);
        String summaryText = summaryTextOrFallback(raw == null ? null : raw.summaryText(), detail);
        List<QuestionEvaluation> evaluations = normalizeEvaluations(raw);
        return new SummaryResult(detail, summaryText, evaluations, resp.tokenUsage());
    }

    /** 把一次调用产出的逐题评价归一化为业务评价列表（对齐轮次，缺省补齐兜底） */
    private List<QuestionEvaluation> normalizeEvaluations(InterviewFinalResult raw) {
        if (raw == null || raw.evaluations() == null) {
            return List.of();
        }
        List<QuestionEvaluation> result = new ArrayList<>();
        for (InterviewFinalResult.QuestionEvaluation e : raw.evaluations()) {
            if (e == null) {
                continue;
            }
            result.add(new QuestionEvaluation(
                    e.roundIndex() == null ? 0 : e.roundIndex(),
                    clamp(e.score(), 50),
                    nvlList(e.strengths(), 3, List.of("回答态度认真")),
                    nvlList(e.weaknesses(), 3, List.of("回答可进一步深化")),
                    nvlText(e.feedback(), "该问题的回答基本符合预期，建议在细节上进一步完善。"),
                    nvlList(e.suggestions(), 3, List.of("建议多结合具体项目经验展开回答"))));
        }
        return result;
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
        return new ScoreDetail(
                clamp(raw.overallScore(), 50),
                dimensions,
                nvlList(raw.strengths(), 3, List.of("候选人态度积极")),
                nvlList(raw.weaknesses(), 3, List.of("部分问题回答不够深入")),
                nvlList(raw.suggestions(), 5, List.of("建议多做模拟面试练习")),
                nvlText(raw.finalVerdict(), "暂不推荐"));
    }

    private ScoreDetail defaultScoreDetail() {
        return new ScoreDetail(50, defaultDimensions(),
                List.of("候选人态度积极"), List.of("部分问题回答不够深入"),
                List.of("建议多做模拟面试练习"), "暂不推荐");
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

    /** 兜底总结文本：由结构化评分拼装 Markdown */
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

    // ===================== 辅助 =====================

    private int clamp(Integer value, int fallback) {
        int v = value == null ? fallback : value;
        return Math.max(0, Math.min(100, v));
    }

    private String nvlText(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value;
    }

    private List<String> nvlList(List<String> value, int max, List<String> fallback) {
        if (value == null || value.isEmpty()) {
            return fallback;
        }
        List<String> list = value.stream()
                .filter(item -> item != null && !item.isBlank())
                .limit(max)
                .toList();
        return list.isEmpty() ? fallback : list;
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
