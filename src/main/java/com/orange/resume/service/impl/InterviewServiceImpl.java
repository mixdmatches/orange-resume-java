package com.orange.resume.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.orange.resume.common.exception.BizException;
import com.orange.resume.common.result.ErrorCode;
import com.orange.resume.mapper.AiSessionMapper;
import com.orange.resume.mapper.AiSessionMessageMapper;
import com.orange.resume.mapper.InterviewSessionMapper;
import com.orange.resume.pojo.dto.CreateInterviewDTO;
import com.orange.resume.pojo.entity.AiSession;
import com.orange.resume.pojo.entity.AiSessionMessage;
import com.orange.resume.pojo.entity.InterviewSession;
import com.orange.resume.pojo.vo.AiCredentialsVO;
import com.orange.resume.pojo.vo.InterviewListItemVO;
import com.orange.resume.pojo.vo.InterviewListVO;
import com.orange.resume.service.AiConfigService;
import com.orange.resume.service.InterviewService;
import com.orange.resume.utils.SseHelper;
import com.orange.resume.utils.TimeUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 面试会话业务实现：创建/列表/详情/删除 + AI 流程（start/answer/ask/finish 状态机）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InterviewServiceImpl implements InterviewService {

    private static final String DELETED = "deleted";

    private final AiSessionMapper sessionMapper;
    private final AiSessionMessageMapper messageMapper;
    private final InterviewSessionMapper interviewMapper;
    private final InterviewLlmService llmService;
    private final AiConfigService aiConfigService;
    private final SseHelper sseHelper;

    @Override
    @Transactional
    public Map<String, Object> createInterview(Integer userId, CreateInterviewDTO dto) {
        String title = dto.jobTitle() != null && !dto.jobTitle().isBlank()
                ? dto.jobTitle() + " 面试" : "面试 - 我的简历";

        AiSession session = new AiSession();
        session.setUserId(userId);
        session.setType("interview");
        session.setTitle(title);
        session.setProviderId(dto.providerId());
        session.setModelId(dto.modelId());
        session.setStatus("active");
        sessionMapper.insert(session);

        InterviewSession interview = new InterviewSession();
        interview.setSessionId(session.getId());
        interview.setResumeText(dto.resumeText());
        interview.setJobTitle(dto.jobTitle());
        interview.setJobDescription(dto.jobDescription());
        interview.setDifficulty(dto.difficulty() == null ? "medium" : dto.difficulty());
        interview.setCategory(dto.category());
        interview.setQuestionCount(dto.questionCount() == null ? 5 : dto.questionCount());
        interview.setCurrentStep("created");
        interviewMapper.insert(interview);

        return serializeInterviewSession(session, interview);
    }

    @Override
    public InterviewListVO listInterviews(Integer userId, int page, int pageSize) {
        var query = Wrappers.<AiSession>lambdaQuery()
                .eq(AiSession::getUserId, userId)
                .eq(AiSession::getType, "interview")
                .ne(AiSession::getStatus, DELETED)
                .orderByDesc(AiSession::getUpdatedAt)
                .last("LIMIT " + pageSize + " OFFSET " + ((page - 1) * pageSize));
        List<AiSession> rows = sessionMapper.selectList(query);
        long total = sessionMapper.selectCount(Wrappers.<AiSession>lambdaQuery()
                .eq(AiSession::getUserId, userId)
                .eq(AiSession::getType, "interview")
                .ne(AiSession::getStatus, DELETED));

        List<InterviewListItemVO> items = rows.stream().map(session -> {
            InterviewSession interview = interviewMapper.selectById(session.getId());
            return new InterviewListItemVO(
                    String.valueOf(session.getId()), session.getTitle(),
                    interview == null || interview.getDifficulty() == null ? "medium" : interview.getDifficulty(),
                    interview == null ? null : interview.getJobTitle(),
                    interview == null ? "created" : interview.getCurrentStep(),
                    interview == null ? 0 : interview.getCurrentRound(),
                    interview == null ? 5 : interview.getQuestionCount(),
                    interview == null ? null : interview.getTotalScore(),
                    TimeUtil.toInstant(session.getCreatedAt()),
                    TimeUtil.toInstant(session.getUpdatedAt()));
        }).toList();
        return new InterviewListVO(items, total, page, pageSize);
    }

    @Override
    public Map<String, Object> getInterview(Integer userId, Long id) {
        AiSession session = requireOwnedSession(userId, id);
        InterviewSession interview = interviewMapper.selectById(id);
        List<AiSessionMessage> messages = messageMapper.selectList(
                Wrappers.<AiSessionMessage>lambdaQuery()
                        .eq(AiSessionMessage::getSessionId, id)
                        .orderByAsc(AiSessionMessage::getId));

        List<Map<String, Object>> questions = new ArrayList<>();
        List<Map<String, Object>> answers = new ArrayList<>();
        List<Map<String, Object>> evaluations = new ArrayList<>();

        for (AiSessionMessage message : messages) {
            Map<String, Object> extra = message.getExtra() == null ? Map.of() : message.getExtra();
            int roundIndex = extra.get("roundIndex") instanceof Number n ? n.intValue() : 0;
            if ("question".equals(message.getKind())) {
                questions.add(Map.of("roundIndex", roundIndex, "question",
                        message.getContent() == null ? "" : message.getContent()));
            } else if ("answer".equals(message.getKind())) {
                answers.add(Map.of("roundIndex", roundIndex, "content",
                        message.getContent() == null ? "" : message.getContent()));
            } else if ("evaluation".equals(message.getKind())) {
                Map<String, Object> evaluation = new LinkedHashMap<>();
                evaluation.put("roundIndex", roundIndex);
                evaluation.put("score", extra.get("score") instanceof Number s ? s : 0);
                evaluation.put("feedback", message.getContent() == null ? "" : message.getContent());
                evaluation.put("strengths", stringList(extra.get("strengths")));
                evaluation.put("weaknesses", stringList(extra.get("weaknesses")));
                evaluation.put("suggestions", stringList(extra.get("suggestions")));
                evaluations.add(evaluation);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", String.valueOf(session.getId()));
        result.put("userId", session.getUserId());
        result.put("resumeText", interview == null ? "" : nvl(interview.getResumeText(), ""));
        result.put("jobTitle", interview == null ? null : interview.getJobTitle());
        result.put("difficulty", interview == null ? "medium" : nvl(interview.getDifficulty(), "medium"));
        result.put("category", interview == null ? null : interview.getCategory());
        result.put("currentStep", interview == null ? "created" : nvl(interview.getCurrentStep(), "created"));
        result.put("totalRounds", interview == null ? 5 : interview.getQuestionCount());
        result.put("answeredRounds", answers.size());
        result.put("totalScore", interview == null ? null : interview.getTotalScore());
        result.put("summary", interview == null ? null : interview.getSummary());
        result.put("scoreDetail", interview == null ? null : interview.getScoreDetail());
        result.put("durationSec", interview == null ? null : interview.getDurationSec());
        result.put("questions", questions);
        result.put("answers", answers);
        result.put("evaluations", evaluations);
        result.put("createdAt", TimeUtil.toInstant(session.getCreatedAt()));
        result.put("updatedAt", TimeUtil.toInstant(session.getUpdatedAt()));
        return result;
    }

    @Override
    public void deleteInterview(Integer userId, Long id) {
        requireOwnedSession(userId, id);
        AiSession session = new AiSession();
        session.setId(id);
        session.setStatus(DELETED);
        sessionMapper.updateById(session);
    }

    // ===================== AI 流程状态机 =====================

    @Override
    public SseEmitter startInterview(Integer userId, Long id) {
        InterviewCtx ctx = findOwnedInterview(userId, id);
        if (!"created".equals(ctx.interview().getCurrentStep())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "面试已开始，请继续作答");
        }
        AiCredentialsVO cred = aiConfigService.resolveCredentials(userId, ctx.session().getProviderId());

        InterviewSession upd = new InterviewSession();
        upd.setSessionId(id);
        upd.setStartedAt(LocalDateTime.now());
        interviewMapper.updateById(upd);

        SseEmitter emitter = sseHelper.create();
        sseHelper.execute(() -> askQuestion(emitter, ctx, cred));
        return emitter;
    }

    @Override
    public Map<String, Object> submitAnswer(Integer userId, Long id, String content) {
        InterviewCtx ctx = findOwnedInterview(userId, id);
        InterviewSession interview = ctx.interview();
        if (!"waiting_answer".equals(interview.getCurrentStep())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "当前没有待回答的题目");
        }
        int currentRound = interview.getCurrentRound() == null ? 0 : interview.getCurrentRound();
        if (hasAnswer(id, currentRound)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "本题已作答，请获取下一题");
        }
        saveMessage(id, "user", "answer", content, Map.<String, Object>of("roundIndex", currentRound));
        boolean isLastRound = currentRound >= interview.getQuestionCount();
        return Map.of("answerRound", currentRound, "isLastRound", isLastRound);
    }

    @Override
    public SseEmitter askNext(Integer userId, Long id) {
        InterviewCtx ctx = findOwnedInterview(userId, id);
        AiCredentialsVO cred = aiConfigService.resolveCredentials(userId, ctx.session().getProviderId());
        SseEmitter emitter = sseHelper.create();
        InterviewSession interview = ctx.interview();
        int currentRound = interview.getCurrentRound() == null ? 0 : interview.getCurrentRound();
        if (currentRound >= interview.getQuestionCount()) {
            sseHelper.execute(() -> summarize(emitter, ctx, cred));
        } else {
            sseHelper.execute(() -> askQuestion(emitter, ctx, cred));
        }
        return emitter;
    }

    @Override
    public SseEmitter finishInterview(Integer userId, Long id) {
        InterviewCtx ctx = findOwnedInterview(userId, id);
        AiCredentialsVO cred = aiConfigService.resolveCredentials(userId, ctx.session().getProviderId());
        SseEmitter emitter = sseHelper.create();
        sseHelper.execute(() -> summarize(emitter, ctx, cred));
        return emitter;
    }

    /** 流式出下一题：推送 question_start → 增量 question → 落库 → question_done；失败仅推 error */
    private void askQuestion(SseEmitter emitter, InterviewCtx ctx, AiCredentialsVO cred) {
        InterviewSession session = ctx.interview();
        int roundIndex = (session.getCurrentRound() == null ? 0 : session.getCurrentRound()) + 1;
        List<InterviewLlmService.HistoryItem> history = getHistory(ctx.session().getId());

        sseHelper.send(emitter, Map.of("event", "question_start", "round", roundIndex,
                "totalRounds", session.getQuestionCount()));
        StringBuilder full = new StringBuilder();
        AtomicBoolean failed = new AtomicBoolean(false);
        try {
            for (String chunk : llmService.streamQuestion(cred, session, roundIndex, history).toIterable()) {
                full.append(chunk);
                sseHelper.send(emitter, Map.of("event", "question", "content", chunk));
            }
        } catch (Exception ex) {
            failed.set(true);
            sseHelper.send(emitter, Map.of("event", "error", "message", safeMessage(ex)));
        }
        if (!failed.get()) {
            saveMessage(ctx.session().getId(), "assistant", "question", full.toString(),
                    Map.<String, Object>of("roundIndex", roundIndex));
            updateRoundAndStep(ctx.session().getId(), roundIndex, "waiting_answer");
            sseHelper.send(emitter, Map.of("event", "question_done", "round", roundIndex,
                    "totalRounds", session.getQuestionCount()));
        }
        sseHelper.complete(emitter);
    }

    /** 生成总结评分：推 summary_start → summary → done → 落库 → finished → 后台逐题评价 */
    private void summarize(SseEmitter emitter, InterviewCtx ctx, AiCredentialsVO cred) {
        List<InterviewLlmService.HistoryItem> qaList = getHistory(ctx.session().getId());
        InterviewLlmService.SummaryResult result;
        try {
            result = llmService.generateSummary(cred, ctx.interview(), qaList);
        } catch (Exception ex) {
            sseHelper.send(emitter, Map.of("event", "error", "message", safeMessage(ex)));
            updateStep(ctx.session().getId(), "finished");
            sseHelper.complete(emitter);
            return;
        }
        sseHelper.send(emitter, Map.of("event", "summary_start"));
        sseHelper.send(emitter, Map.of("event", "summary", "content", result.summaryText()));
        saveSummary(ctx.session().getId(), result);
        sseHelper.send(emitter, Map.of("event", "done",
                "totalScore", result.scoreDetail().overallScore(),
                "summary", result.summaryText(),
                "scoreDetail", result.scoreDetail()));
        updateStep(ctx.session().getId(), "finished");
        sseHelper.complete(emitter);
        runSilentEvaluate(ctx, cred);
    }

    /** 后台串行逐题评价，单题失败不影响整体（对齐原 TS runSilentEvaluate） */
    private void runSilentEvaluate(InterviewCtx ctx, AiCredentialsVO cred) {
        sseHelper.execute(() -> {
            List<InterviewLlmService.HistoryItem> qaList = getHistory(ctx.session().getId());
            for (InterviewLlmService.HistoryItem qa : qaList) {
                if (qa.answer() == null || qa.answer().isBlank()) continue;
                try {
                    InterviewLlmService.QuestionEvaluation eval = llmService.evaluateAnswer(
                            cred, ctx.interview(), qa, ctx.interview().getQuestionCount());
                    saveEvaluation(ctx.session().getId(), qa.round(), eval);
                } catch (Exception ex) {
                    log.warn("[Interview] 后台评价第 {} 题失败", qa.round(), ex);
                }
            }
        });
    }

    // ===================== 流程辅助 =====================

    /** 校验会话归属 + 面试类型 + 未结束，返回会话与面试扩展 */
    private InterviewCtx findOwnedInterview(Integer userId, Long id) {
        AiSession session = requireOwnedSession(userId, id);
        if (!"interview".equals(session.getType())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该会话不是面试会话");
        }
        InterviewSession interview = interviewMapper.selectById(id);
        if (interview == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该会话不是面试会话");
        }
        if ("finished".equals(interview.getCurrentStep())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "面试已结束");
        }
        return new InterviewCtx(session, interview);
    }

    private record InterviewCtx(AiSession session, InterviewSession interview) {
    }

    /** 查询历史问答（question 与 answer 按 round 配对） */
    private List<InterviewLlmService.HistoryItem> getHistory(Long sessionId) {
        List<AiSessionMessage> rows = messageMapper.selectList(Wrappers.<AiSessionMessage>lambdaQuery()
                .eq(AiSessionMessage::getSessionId, sessionId)
                .in(AiSessionMessage::getKind, List.of("question", "answer"))
                .orderByAsc(AiSessionMessage::getId));
        Map<Integer, String[]> pairs = new LinkedHashMap<>();
        for (AiSessionMessage m : rows) {
            int round = roundOf(m);
            String[] pair = pairs.computeIfAbsent(round, k -> new String[2]);
            if ("question".equals(m.getKind())) pair[0] = m.getContent();
            else pair[1] = m.getContent();
        }
        List<InterviewLlmService.HistoryItem> list = new ArrayList<>();
        pairs.forEach((round, pair) -> list.add(
                new InterviewLlmService.HistoryItem(round, nvl(pair[0], ""), nvl(pair[1], ""))));
        return list;
    }

    private int roundOf(AiSessionMessage m) {
        Map<String, Object> extra = m.getExtra();
        if (extra != null && extra.get("roundIndex") instanceof Number n) return n.intValue();
        return 0;
    }

    private boolean hasAnswer(Long sessionId, int round) {
        List<AiSessionMessage> answers = messageMapper.selectList(Wrappers.<AiSessionMessage>lambdaQuery()
                .eq(AiSessionMessage::getSessionId, sessionId)
                .eq(AiSessionMessage::getKind, "answer"));
        return answers.stream().anyMatch(m -> roundOf(m) == round);
    }

    private void saveMessage(Long sessionId, String role, String kind, String content, Map<String, Object> extra) {
        AiSessionMessage msg = new AiSessionMessage();
        msg.setSessionId(sessionId);
        msg.setRole(role);
        msg.setKind(kind);
        msg.setContent(content);
        msg.setExtra(extra);
        messageMapper.insert(msg);
    }

    private void saveEvaluation(Long sessionId, int round, InterviewLlmService.QuestionEvaluation eval) {
        Map<String, Object> extra = new LinkedHashMap<>();
        extra.put("roundIndex", round);
        extra.put("score", eval.score());
        extra.put("strengths", eval.strengths());
        extra.put("weaknesses", eval.weaknesses());
        extra.put("suggestions", eval.suggestions());
        saveMessage(sessionId, "assistant", "evaluation", eval.feedback(), extra);
    }

    private void saveSummary(Long sessionId, InterviewLlmService.SummaryResult result) {
        InterviewSession upd = new InterviewSession();
        upd.setSessionId(sessionId);
        upd.setTotalScore(BigDecimal.valueOf(result.scoreDetail().overallScore()));
        upd.setSummary(result.summaryText());
        upd.setScoreDetail(llmService.scoreDetailToMap(result.scoreDetail()));
        interviewMapper.updateById(upd);
    }

    private void updateRoundAndStep(Long sessionId, int round, String step) {
        InterviewSession upd = new InterviewSession();
        upd.setSessionId(sessionId);
        upd.setCurrentRound(round);
        upd.setCurrentStep(step);
        interviewMapper.updateById(upd);
    }

    private void updateStep(Long sessionId, String step) {
        InterviewSession upd = new InterviewSession();
        upd.setSessionId(sessionId);
        upd.setCurrentStep(step);
        interviewMapper.updateById(upd);
    }

    // ===================== 原有辅助 =====================

    private AiSession requireOwnedSession(Integer userId, Long id) {
        AiSession session = sessionMapper.selectById(id);
        if (session == null || !session.getUserId().equals(userId) || DELETED.equals(session.getStatus())) {
            throw new BizException(ErrorCode.NOT_FOUND, "面试不存在");
        }
        return session;
    }

    private Map<String, Object> serializeInterviewSession(AiSession session, InterviewSession interview) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", String.valueOf(session.getId()));
        result.put("userId", session.getUserId());
        result.put("type", session.getType());
        result.put("title", session.getTitle());
        result.put("providerId", session.getProviderId());
        result.put("modelId", session.getModelId());
        result.put("status", session.getStatus());
        result.put("interviewStep", interview.getCurrentStep());
        result.put("resumeText", interview.getResumeText());
        result.put("jobTitle", interview.getJobTitle());
        result.put("difficulty", interview.getDifficulty());
        result.put("category", interview.getCategory());
        result.put("jobDescription", interview.getJobDescription());
        result.put("questionCount", interview.getQuestionCount());
        result.put("totalScore", interview.getTotalScore());
        result.put("summary", interview.getSummary());
        result.put("scoreDetail", interview.getScoreDetail());
        result.put("durationSec", interview.getDurationSec());
        result.put("startedAt", TimeUtil.toInstant(interview.getStartedAt()));
        result.put("createdAt", TimeUtil.toInstant(session.getCreatedAt()));
        result.put("updatedAt", TimeUtil.toInstant(session.getUpdatedAt()));
        return result;
    }

    private String nvl(String value, String fallback) {
        return value == null ? fallback : value;
    }

    @SuppressWarnings("unchecked")
    private List<String> stringList(Object value) {
        if (value instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return List.of();
    }

    private String safeMessage(Throwable ex) {
        String msg = ex.getMessage();
        return (msg != null && !msg.isBlank()) ? msg : "AI 服务调用失败";
    }
}
