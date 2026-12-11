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
import com.orange.resume.pojo.vo.InterviewListItemVO;
import com.orange.resume.pojo.vo.InterviewListVO;
import com.orange.resume.service.InterviewService;
import com.orange.resume.security.LoginUser;
import com.orange.resume.utils.SseHelper;
import com.orange.resume.utils.TimeUtil;
import dev.langchain4j.model.output.TokenUsage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

@Slf4j
@Service
@RequiredArgsConstructor
public class InterviewServiceImpl implements InterviewService {

    private static final String DELETED = "deleted";

    /**
     * 面试流程状态：已创建 / 等待作答 / 总结生成中 / 已结束。
     * 取值必须落在 interview_session.currentStep 的 ENUM 定义内，
     * 否则 MySQL 严格模式会抛 Data truncated for column 'currentStep'。
     */
    private static final String STEP_CREATED = "created";
    private static final String STEP_WAITING_ANSWER = "waiting_answer";
    private static final String STEP_SUMMARIZING = "summarizing";
    private static final String STEP_FINISHED = "finished";

    private final AiSessionMapper sessionMapper;
    private final AiSessionMessageMapper messageMapper;
    private final InterviewSessionMapper interviewMapper;
    private final InterviewLlmService llmService;
    private final SseHelper sseHelper;

    @Override
    @Transactional
    public Map<String, Object> createInterview(CreateInterviewDTO dto) {
        Integer userId = LoginUser.current().userId();
        String title = dto.jobTitle() != null && !dto.jobTitle().isBlank()
                ? dto.jobTitle() + " 面试" : "面试 - 我的简历";

        AiSession session = new AiSession();
        session.setUserId(userId);
        session.setType("interview");
        session.setTitle(title);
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
        interview.setCurrentStep(STEP_CREATED);
        interviewMapper.insert(interview);

        return serializeInterviewSession(session, interview);
    }

    @Override
    public InterviewListVO listInterviews(int page, int pageSize) {
        Integer userId = LoginUser.current().userId();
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
                    interview == null ? STEP_CREATED : interview.getCurrentStep(),
                    interview == null ? 0 : interview.getCurrentRound(),
                    interview == null ? 5 : interview.getQuestionCount(),
                    interview == null ? null : interview.getTotalScore(),
                    TimeUtil.toInstant(session.getCreatedAt()),
                    TimeUtil.toInstant(session.getUpdatedAt()));
        }).toList();
        return new InterviewListVO(items, total, page, pageSize);
    }

    @Override
    public Map<String, Object> getInterview(Long id) {
        AiSession session = requireOwnedSession(id);
        InterviewSession interview = interviewMapper.selectById(id);
        List<AiSessionMessage> messages = messageMapper.selectList(
                Wrappers.<AiSessionMessage>lambdaQuery()
                        .eq(AiSessionMessage::getSessionId, id)
                        .orderByAsc(AiSessionMessage::getId));

        List<Map<String, Object>> questions = new ArrayList<>();
        List<Map<String, Object>> answers = new ArrayList<>();
        long promptTokens = 0;
        long completionTokens = 0;

        for (AiSessionMessage message : messages) {
            Map<String, Object> extra = message.getExtra() == null ? Map.of() : message.getExtra();
            int roundIndex = extra.get("roundIndex") instanceof Number n ? n.intValue() : 0;
            promptTokens += message.getPromptTokens() == null ? 0 : message.getPromptTokens();
            completionTokens += message.getCompletionTokens() == null ? 0 : message.getCompletionTokens();
            if ("question".equals(message.getKind())) {
                questions.add(Map.of("roundIndex", roundIndex, "question",
                        message.getContent() == null ? "" : message.getContent()));
            } else if ("answer".equals(message.getKind())) {
                answers.add(Map.of("roundIndex", roundIndex, "content",
                        message.getContent() == null ? "" : message.getContent()));
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", String.valueOf(session.getId()));
        result.put("userId", session.getUserId());
        result.put("resumeText", interview == null ? "" : nvl(interview.getResumeText(), ""));
        result.put("jobTitle", interview == null ? null : interview.getJobTitle());
        result.put("difficulty", interview == null ? "medium" : nvl(interview.getDifficulty(), "medium"));
        result.put("category", interview == null ? null : interview.getCategory());
        result.put("currentStep", interview == null ? STEP_CREATED : nvl(interview.getCurrentStep(), STEP_CREATED));
        result.put("totalRounds", interview == null ? 5 : interview.getQuestionCount());
        result.put("answeredRounds", answers.size());
        result.put("totalScore", interview == null ? null : interview.getTotalScore());
        result.put("summary", interview == null ? null : interview.getSummary());
        result.put("scoreDetail", interview == null ? null : interview.getScoreDetail());
        result.put("plan", interview == null ? null : interview.getPlan());
        result.put("coveredDimensions", interview == null ? List.of() : nvlList(interview.getCoveredDimensions()));
        result.put("durationSec", interview == null ? null : interview.getDurationSec());
        result.put("questions", questions);
        result.put("answers", answers);
        result.put("tokenUsage", Map.of(
                "promptTokens", promptTokens,
                "completionTokens", completionTokens,
                "totalTokens", promptTokens + completionTokens));
        result.put("createdAt", TimeUtil.toInstant(session.getCreatedAt()));
        result.put("updatedAt", TimeUtil.toInstant(session.getUpdatedAt()));
        return result;
    }

    @Override
    public void deleteInterview(Long id) {
        requireOwnedSession(id);
        AiSession session = new AiSession();
        session.setId(id);
        session.setStatus(DELETED);
        sessionMapper.updateById(session);
    }

    // ===================== AI 流程状态机 =====================

    @Override
    public SseEmitter startInterview(Long id) {
        InterviewCtx ctx = findOwnedInterview(id);
        if (!STEP_CREATED.equals(ctx.interview().getCurrentStep())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "面试已开始，请继续作答");
        }
        InterviewSession upd = new InterviewSession();
        upd.setSessionId(id);
        upd.setStartedAt(TimeUtil.nowUtc());
        interviewMapper.updateById(upd);

        SseEmitter emitter = sseHelper.create();
        sseHelper.execute(() -> startAndAsk(emitter, ctx));
        return emitter;
    }

    /** 开始面试：先发送 plan_start，生成考察计划落库，再流式出第一题 */
    private void startAndAsk(SseEmitter emitter, InterviewCtx ctx) {
        sseHelper.send(emitter, Map.of("event", "plan_start"));
        try {
            InterviewLlmService.PlanResult plan = llmService.generatePlan(ctx.interview());
            savePlan(ctx.session().getId(), plan.planMap());
            sseHelper.send(emitter, Map.of("event", "plan", "plan", plan.planMap()));
        } catch (Exception ex) {
            // 计划生成失败不阻断面试：降级为无计划出题，仅提示
            log.warn("[Interview] 考察计划生成失败，降级为无计划出题", ex);
            sseHelper.send(emitter, Map.of("event", "plan", "plan", Map.of("dimensions", List.of())));
        }
        askQuestion(emitter, ctx);
    }

    @Override
    public Map<String, Object> submitAnswer(Long id, String content) {
        InterviewCtx ctx = findOwnedInterview(id);
        InterviewSession interview = ctx.interview();
        if (!STEP_WAITING_ANSWER.equals(interview.getCurrentStep())) {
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
    public SseEmitter askNext(Long id) {
        InterviewCtx ctx = findOwnedInterview(id);
        InterviewSession interview = ctx.interview();
        int currentRound = interview.getCurrentRound() == null ? 0 : interview.getCurrentRound();
        // 防止跳过作答直接空转轮次：已出题但未作答时不允许进入下一轮
        if (currentRound > 0 && !hasAnswer(id, currentRound)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "当前题尚未作答，请先提交回答");
        }
        // 首题经 /ask 触发时补记开始时间，保证面试时长可计算
        markStartedIfAbsent(id, interview);
        boolean lastRound = currentRound >= interview.getQuestionCount();
        // 进入总结前原子抢占 summarizing 态：并发请求只有一个能成功，避免重复生成总结与逐题评价
        if (lastRound) {
            claimFinishing(id);
        }

        SseEmitter emitter = sseHelper.create();
        if (lastRound) {
            sseHelper.execute(() -> summarize(emitter, ctx));
        } else {
            sseHelper.execute(() -> askQuestion(emitter, ctx));
        }
        return emitter;
    }

    @Override
    public SseEmitter finishInterview(Long id) {
        InterviewCtx ctx = findOwnedInterview(id);
        // 零回答时生成总结只会得到一份凭空的总评，直接拒绝
        if (answeredCount(id) == 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "尚未作答任何题目，无法生成总结");
        }
        // 原子抢占 summarizing 态，并发 /finish 只有一个能成功
        claimFinishing(id);
        SseEmitter emitter = sseHelper.create();
        sseHelper.execute(() -> summarize(emitter, ctx));
        return emitter;
    }

    /** 流式出下一题：推送 question_start → 增量 question → 落库 → question_done；失败仅推 error */
    private void askQuestion(SseEmitter emitter, InterviewCtx ctx) {
        InterviewSession session = ctx.interview();
        int roundIndex = (session.getCurrentRound() == null ? 0 : session.getCurrentRound()) + 1;
        String planHint = buildPlanHint(ctx.session().getId());

        sseHelper.send(emitter, Map.of("event", "question_start", "round", roundIndex,
                "totalRounds", session.getQuestionCount()));
        StringBuilder full = new StringBuilder();
        AtomicBoolean failed = new AtomicBoolean(false);
        AtomicReference<TokenUsage> usageRef = new AtomicReference<>();
        try {
            for (String chunk : llmService.streamQuestion(session, roundIndex, planHint, usageRef).toIterable()) {
                full.append(chunk);
                sseHelper.send(emitter, Map.of("event", "question", "content", chunk));
            }
        } catch (Exception ex) {
            failed.set(true);
            sseHelper.send(emitter, Map.of("event", "error", "message", safeMessage(ex)));
        }
        if (!failed.get()) {
            saveQuestion(ctx.session().getId(), roundIndex, full.toString(), usageRef.get());
            updateRoundAndStep(ctx.session().getId(), roundIndex, STEP_WAITING_ANSWER);
            markNextDimensionCovered(ctx.session().getId());
            sseHelper.send(emitter, Map.of("event", "question_done", "round", roundIndex,
                    "totalRounds", session.getQuestionCount()));
        }
        sseHelper.complete(emitter);
    }

    /** 把考察计划中的下一个未覆盖维度标记为已覆盖（出题提示词已要求模型按顺序选维度） */
    private void markNextDimensionCovered(Long sessionId) {
        InterviewSession current = interviewMapper.selectById(sessionId);
        if (current == null) {
            return;
        }
        List<String> dimensions = planDimensionNames(current.getPlan());
        List<String> covered = current.getCoveredDimensions() == null
                ? new ArrayList<>() : new ArrayList<>(current.getCoveredDimensions());
        for (String dim : dimensions) {
            if (!covered.contains(dim)) {
                covered.add(dim);
                break;
            }
        }
        InterviewSession upd = new InterviewSession();
        upd.setSessionId(sessionId);
        upd.setCoveredDimensions(covered);
        interviewMapper.updateById(upd);
    }

    /** 从计划 Map 提取维度名称列表 */
    @SuppressWarnings("unchecked")
    private List<String> planDimensionNames(Map<String, Object> plan) {
        if (plan == null || !(plan.get("dimensions") instanceof List<?> dims)) {
            return List.of();
        }
        List<String> names = new ArrayList<>();
        for (Object item : dims) {
            if (item instanceof Map<?, ?> m && m.get("name") instanceof String name && !name.isBlank()) {
                names.add(name);
            }
        }
        return names;
    }

    /** 拼出题用的计划提示：当前计划 + 已覆盖维度 */
    private String buildPlanHint(Long sessionId) {
        InterviewSession current = interviewMapper.selectById(sessionId);
        if (current == null || current.getPlan() == null) {
            return "（无考察计划）";
        }
        List<String> dimensions = planDimensionNames(current.getPlan());
        List<String> covered = current.getCoveredDimensions() == null
                ? List.of() : current.getCoveredDimensions();
        if (dimensions.isEmpty()) {
            return "（无考察计划）";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("考察维度（按顺序）：");
        sb.append(String.join("、", dimensions));
        sb.append("\n已覆盖维度：");
        sb.append(covered.isEmpty() ? "无" : String.join("、", covered));
        sb.append("\n本轮请从尚未覆盖的维度中选择出题。");
        return sb.toString();
    }

    /** 落库考察计划 */
    private void savePlan(Long sessionId, Map<String, Object> planMap) {
        InterviewSession upd = new InterviewSession();
        upd.setSessionId(sessionId);
        upd.setPlan(planMap);
        interviewMapper.updateById(upd);
    }

    /** 落库题目，附带出题调用的 token 用量 */
    private void saveQuestion(Long sessionId, int round, String content, TokenUsage usage) {
        AiSessionMessage msg = new AiSessionMessage();
        msg.setSessionId(sessionId);
        msg.setRole("assistant");
        msg.setKind("question");
        msg.setContent(content);
        msg.setExtra(Map.<String, Object>of("roundIndex", round));
        if (usage != null) {
            msg.setPromptTokens(usage.inputTokenCount());
            msg.setCompletionTokens(usage.outputTokenCount());
        }
        messageMapper.insert(msg);
    }

    /** 生成总结评分：推 summary_start → summary → done → 落库（总结 + 逐题评价）→ finished */
    private void summarize(SseEmitter emitter, InterviewCtx ctx) {
        List<InterviewLlmService.HistoryItem> qaList = getHistory(ctx.session().getId());
        InterviewLlmService.SummaryResult result;
        try {
            result = llmService.generateFinal(ctx.interview(), qaList);
        } catch (Exception ex) {
            // 评分生成失败不静默：把失败原因落库到 summary，前端历史详情能看到明确提示，避免"已结束但无评价"的困惑
            log.error("[Interview] 生成综合评价失败, sessionId={}", ctx.session().getId(), ex);
            String errMsg = safeMessage(ex);
            saveSummaryFailure(ctx.session().getId(), errMsg);
            sseHelper.send(emitter, Map.of("event", "error", "message", errMsg));
            markFinished(ctx);
            sseHelper.complete(emitter);
            return;
        }
        // 先落库评分并推进状态机（核心流程，不受 SSE 推送影响），再尽力推送 SSE 事件
        saveSummary(ctx.session().getId(), result);
        markFinished(ctx);
        sseHelper.send(emitter, Map.of("event", "summary_start"));
        sseHelper.send(emitter, Map.of("event", "summary", "content", result.summaryText()));
        sseHelper.send(emitter, Map.of("event", "done",
                "totalScore", result.scoreDetail().overallScore(),
                "summary", result.summaryText(),
                "scoreDetail", result.scoreDetail()));
        sseHelper.complete(emitter);
    }

    // ===================== 流程辅助 =====================

    /** 校验会话归属 + 面试类型 + 未结束，返回会话与面试扩展 */
    private InterviewCtx findOwnedInterview(Long id) {
        AiSession session = requireOwnedSession(id);
        if (!"interview".equals(session.getType())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该会话不是面试会话");
        }
        InterviewSession interview = interviewMapper.selectById(id);
        if (interview == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该会话不是面试会话");
        }
        if (STEP_FINISHED.equals(interview.getCurrentStep())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "面试已结束");
        }
        if (STEP_SUMMARIZING.equals(interview.getCurrentStep())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "总结生成中，请勿重复提交");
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

    /** 指定轮次是否已有非空回答 */
    private boolean hasAnswer(Long sessionId, int round) {
        return getHistory(sessionId).stream()
                .anyMatch(h -> h.round() == round && !h.answer().isBlank());
    }

    /** 已作答的轮次数 */
    private long answeredCount(Long sessionId) {
        return getHistory(sessionId).stream()
                .filter(h -> !h.answer().isBlank())
                .count();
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

    private void saveSummary(Long sessionId, InterviewLlmService.SummaryResult result) {
        InterviewSession upd = new InterviewSession();
        upd.setSessionId(sessionId);
        upd.setTotalScore(BigDecimal.valueOf(result.scoreDetail().overallScore()));
        upd.setSummary(result.summaryText());
        upd.setScoreDetail(llmService.scoreDetailToMap(result.scoreDetail()));
        interviewMapper.updateById(upd);
        saveTokenUsage(sessionId, result.tokenUsage());
    }

    /** 评分生成失败时，把失败原因落库到 summary，历史详情可见，避免"已结束但无评价"静默 */
    private void saveSummaryFailure(Long sessionId, String errMsg) {
        InterviewSession upd = new InterviewSession();
        upd.setSessionId(sessionId);
        upd.setSummary("评价生成失败：" + errMsg);
        interviewMapper.updateById(upd);
    }

    /**
     * 将 token 用量写入一条诊断消息，便于成本观测。
     *
     * <p>这是旁路观测，失败绝不能影响主流程（否则会中断 summarize 的状态机推进）：
     * 内部 catch 所有异常仅记日志。kind 固定用 "normal"（ai_session_message.kind 是 ENUM，
     * 取值仅 question/answer/evaluation/normal，"summary" 越界会触发 Data truncated），
     * 与普通消息的区分靠 extra 里的 usage 标记。
     */
    private void saveTokenUsage(Long sessionId, dev.langchain4j.model.output.TokenUsage usage) {
        if (usage == null) {
            return;
        }
        Integer prompt = usage.inputTokenCount();
        Integer completion = usage.outputTokenCount();
        if ((prompt == null || prompt == 0) && (completion == null || completion == 0)) {
            return;
        }
        try {
            AiSessionMessage msg = new AiSessionMessage();
            msg.setSessionId(sessionId);
            msg.setRole("assistant");
            msg.setKind("normal");
            msg.setContent("");
            msg.setPromptTokens(prompt);
            msg.setCompletionTokens(completion);
            msg.setExtra(Map.of("usage", "token"));
            messageMapper.insert(msg);
        } catch (Exception ex) {
            log.warn("[Interview] 落库 token 用量失败（不影响主流程）, sessionId={}", sessionId, ex);
        }
    }

    private void updateRoundAndStep(Long sessionId, int round, String step) {
        InterviewSession upd = new InterviewSession();
        upd.setSessionId(sessionId);
        upd.setCurrentRound(round);
        upd.setCurrentStep(step);
        interviewMapper.updateById(upd);
    }

    /** 补记开始时间：首题经 /ask 触发时 startedAt 仍为空，需补上以便计算时长 */
    private void markStartedIfAbsent(Long sessionId, InterviewSession interview) {
        if (interview.getStartedAt() != null) {
            return;
        }
        InterviewSession upd = new InterviewSession();
        upd.setSessionId(sessionId);
        upd.setStartedAt(TimeUtil.nowUtc());
        interviewMapper.updateById(upd);
    }

    /**
     * 原子抢占「总结生成中」状态：仅当当前状态既非 finished 也非 summarizing 时才更新成功。
     * 依靠数据库单条 UPDATE 的行级原子性，并发请求中只有一个影响行数为 1，
     * 其余为 0 并抛出异常，从而杜绝重复生成总结、重复写入逐题评价。
     */
    private void claimFinishing(Long sessionId) {
        int updated = interviewMapper.update(null, Wrappers.<InterviewSession>lambdaUpdate()
                .set(InterviewSession::getCurrentStep, STEP_SUMMARIZING)
                .eq(InterviewSession::getSessionId, sessionId)
                .and(w -> w.isNull(InterviewSession::getCurrentStep)
                        .or()
                        .notIn(InterviewSession::getCurrentStep, List.of(STEP_FINISHED, STEP_SUMMARIZING))));
        if (updated == 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "面试已结束或正在生成总结，请勿重复提交");
        }
    }

    /** 标记面试结束：置为 finished 并写入面试时长（开始时间缺失时时长留空） */
    private void markFinished(InterviewCtx ctx) {
        InterviewSession upd = new InterviewSession();
        upd.setSessionId(ctx.session().getId());
        upd.setCurrentStep(STEP_FINISHED);
        upd.setDurationSec(durationSecOf(ctx.interview()));
        interviewMapper.updateById(upd);
    }

    /** 面试时长（秒）：从开始时间到此刻，缺失开始时间时返回 null */
    private Integer durationSecOf(InterviewSession interview) {
        LocalDateTime startedAt = interview == null ? null : interview.getStartedAt();
        if (startedAt == null) {
            return null;
        }
        long seconds = Duration.between(startedAt, TimeUtil.nowUtc()).getSeconds();
        return (int) Math.max(0L, seconds);
    }

    // ===================== 原有辅助 =====================

    private AiSession requireOwnedSession(Long id) {
        AiSession session = sessionMapper.selectById(id);
        if (session == null || !session.getUserId().equals(LoginUser.current().userId())
                || DELETED.equals(session.getStatus())) {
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

    private List<String> nvlList(List<String> value) {
        return value == null ? List.of() : value;
    }

    private String safeMessage(Throwable ex) {
        String msg = ex.getMessage();
        return (msg != null && !msg.isBlank()) ? msg : "AI 服务调用失败";
    }
}
