package com.orange.resume.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.orange.resume.common.exception.BizException;
import com.orange.resume.common.result.ErrorCode;
import com.orange.resume.mapper.JobApplicationEventMapper;
import com.orange.resume.mapper.JobApplicationMapper;
import com.orange.resume.mapper.ResumeMapper;
import com.orange.resume.pojo.dto.CreateJobApplicationDTO;
import com.orange.resume.pojo.dto.UpdateJobApplicationDTO;
import com.orange.resume.pojo.dto.UpdateJobApplicationStatusDTO;
import com.orange.resume.pojo.entity.JobApplication;
import com.orange.resume.pojo.entity.JobApplicationEvent;
import com.orange.resume.pojo.entity.Resume;
import com.orange.resume.pojo.enums.JobApplicationStatus;
import com.orange.resume.pojo.vo.JobApplicationBoardColumnVO;
import com.orange.resume.pojo.vo.JobApplicationBoardVO;
import com.orange.resume.pojo.vo.JobApplicationDetailVO;
import com.orange.resume.pojo.vo.JobApplicationEventVO;
import com.orange.resume.pojo.vo.JobApplicationStageDurationVO;
import com.orange.resume.pojo.vo.JobApplicationStatsVO;
import com.orange.resume.pojo.vo.JobApplicationStatusCountVO;
import com.orange.resume.pojo.vo.JobApplicationVO;
import com.orange.resume.service.JobApplicationService;
import com.orange.resume.utils.TimeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.DoubleSummaryStatistics;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 求职流程看板业务实现：投递记录 CRUD + 状态流转 + 时间线 + 统计
 */
@Service
@RequiredArgsConstructor
public class JobApplicationServiceImpl implements JobApplicationService {

    /** 未配置提醒阈值时的默认天数 */
    private static final int DEFAULT_STALE_DAYS = 14;

    private final JobApplicationMapper applicationMapper;
    private final JobApplicationEventMapper eventMapper;
    private final ResumeMapper resumeMapper;
    private final TransactionTemplate transactionTemplate;

    /**
     * 新增投递记录（幂等）
     * @param userId 当前登录用户 ID
     * @param dto    投递信息
     * @return 新建的投递卡片；重复提交时返回已存在的投递卡片
     */
    @Override
    public JobApplicationVO create(Integer userId, CreateJobApplicationDTO dto) {
        try {
            return transactionTemplate.execute(status -> doCreate(userId, dto));
        } catch (DuplicateKeyException e) {
            JobApplication existing = findExisting(userId, dto);
            if (existing == null) {
                throw new BizException(ErrorCode.USER_ALREADY_EXISTS, "该投递记录已存在");
            }
            return toVO(existing, TimeUtil.nowUtc(), DEFAULT_STALE_DAYS);
        }
    }

    /**
     * 实际落库逻辑，由 create 包裹在事务中调用
     */
    private JobApplicationVO doCreate(Integer userId, CreateJobApplicationDTO dto) {
        JobApplicationStatus status = dto.status() == null || dto.status().isBlank()
                ? JobApplicationStatus.APPLIED
                : JobApplicationStatus.of(dto.status());

        JobApplication app = new JobApplication();
        app.setUserId(userId);
        app.setCompany(dto.company().trim());
        app.setJobTitle(dto.jobTitle().trim());
        app.setJobDescription(dto.jobDescription());
        app.setNote(dto.note());
        app.setStatus(status.getCode());

        String resumeId = dto.resumeId();
        if (resumeId != null && !resumeId.isBlank()) {
            Resume resume = resumeMapper.selectById(resumeId);
            if (resume == null) {
                throw new BizException(ErrorCode.NOT_FOUND, "关联的简历不存在");
            }
            if (!resume.getUserId().equals(userId)) {
                throw new BizException(ErrorCode.FORBIDDEN, "无权限关联该简历");
            }
            app.setResumeId(resumeId);
            app.setResumeTitle(resume.getTitle());
        }

        LocalDateTime appliedAt = resolveAppliedAt(dto);
        app.setAppliedAt(appliedAt);
        app.setStatusChangedAt(appliedAt);
        applicationMapper.insert(app);

        insertEvent(app, null, status.getCode(), dto.note(), appliedAt);
        return toVO(app, TimeUtil.nowUtc(), DEFAULT_STALE_DAYS);
    }

    /**
     * 按去重键回查已存在的投递记录，日期按天比较以对齐唯一索引
     */
    private JobApplication findExisting(Integer userId, CreateJobApplicationDTO dto) {
        LocalDateTime appliedAt = resolveAppliedAt(dto);
        return applicationMapper.selectOne(Wrappers.<JobApplication>lambdaQuery()
                .eq(JobApplication::getUserId, userId)
                .eq(JobApplication::getCompany, dto.company().trim())
                .eq(JobApplication::getJobTitle, dto.jobTitle().trim())
                .apply("DATE(appliedAt) = DATE({0})", appliedAt)
                .last("LIMIT 1"));
    }

    /**
     * 解析投递时间：未传则取当前时间，传了则按毫秒时间戳转换
     */
    private LocalDateTime resolveAppliedAt(CreateJobApplicationDTO dto) {
        return dto.appliedAt() == null ? TimeUtil.nowUtc() : TimeUtil.fromEpochMilli(dto.appliedAt());
    }

    /**
     * 查询当前用户投递列表
     *
     * @param userId    当前登录用户 ID
     * @param staleDays 无进展提醒阈值（天），非法值回落默认 14 天
     * @return 投递卡片列表
     */
    @Override
    public List<JobApplicationVO> list(Integer userId, int staleDays) {
        LocalDateTime now = TimeUtil.nowUtc();
        int threshold = normalizeStaleDays(staleDays);
        return selectByUser(userId).stream()
                .map(app -> toVO(app, now, threshold))
                .toList();
    }

    /**
     * 查询投递详情
     * @param userId    当前登录用户 ID
     * @param id        投递记录 ID
     * @param staleDays 无进展提醒阈值（天）
     * @return 投递卡片与时间线
     */
    @Override
    public JobApplicationDetailVO detail(Integer userId, Long id, int staleDays) {
        JobApplication app = getWithOwnerCheck(userId, id);
        int threshold = normalizeStaleDays(staleDays);
        LocalDateTime now = TimeUtil.nowUtc();
        List<JobApplicationEvent> events = eventMapper.selectList(Wrappers.<JobApplicationEvent>lambdaQuery()
                .eq(JobApplicationEvent::getApplicationId, id)
                .orderByAsc(JobApplicationEvent::getOccurredAt)
                .orderByAsc(JobApplicationEvent::getId));
        List<JobApplicationEventVO> timeline = events.stream()
                .map(e -> new JobApplicationEventVO(
                        e.getId(), e.getFromStatus(), JobApplicationStatus.labelOf(e.getFromStatus()),
                        e.getToStatus(), JobApplicationStatus.labelOf(e.getToStatus()),
                        e.getNote(), TimeUtil.toInstant(e.getOccurredAt())))
                .toList();
        return new JobApplicationDetailVO(toVO(app, now, threshold), timeline);
    }

    /**
     * 更新投递基础信息
     * @param userId 当前登录用户 ID
     * @param id     投递记录 ID
     * @param dto    待更新字段
     * @return 更新后的投递卡片
     */
    @Override
    @Transactional
    public JobApplicationVO update(Integer userId, Long id, UpdateJobApplicationDTO dto) {
        getWithOwnerCheck(userId, id);

        JobApplication patch = new JobApplication();
        patch.setId(id);
        patch.setCompany(trimToNull(dto.company()));
        patch.setJobTitle(trimToNull(dto.jobTitle()));
        patch.setJobDescription(dto.jobDescription());
        patch.setNote(dto.note());
        if (dto.appliedAt() != null) {
            patch.setAppliedAt(TimeUtil.fromEpochMilli(dto.appliedAt()));
        }

        boolean unbindResume = false;
        if (dto.resumeId() != null) {
            if (dto.resumeId().isBlank()) {
                unbindResume = true;
            } else {
                Resume resume = resumeMapper.selectById(dto.resumeId());
                if (resume == null) {
                    throw new BizException(ErrorCode.NOT_FOUND, "关联的简历不存在");
                }
                if (!resume.getUserId().equals(userId)) {
                    throw new BizException(ErrorCode.FORBIDDEN, "无权限关联该简历");
                }
                patch.setResumeId(resume.getId());
                patch.setResumeTitle(resume.getTitle());
            }
        }

        // 解绑必须显式 set null，无法借助 updateById 的 null 忽略策略
        if (unbindResume) {
            applicationMapper.update(Wrappers.<JobApplication>lambdaUpdate()
                    .eq(JobApplication::getId, id)
                    .set(JobApplication::getResumeId, null)
                    .set(JobApplication::getResumeTitle, null));
        }
        applicationMapper.updateById(patch);
        return toVO(applicationMapper.selectById(id), TimeUtil.nowUtc(), DEFAULT_STALE_DAYS);
    }

    /**
     * 变更投递状态
     * @param userId 当前登录用户 ID
     * @param id     投递记录 ID
     * @param dto    目标状态与备注
     * @return 变更后的投递卡片
     */
    @Override
    @Transactional
    public JobApplicationVO changeStatus(Integer userId, Long id, UpdateJobApplicationStatusDTO dto) {
        JobApplication app = getWithOwnerCheck(userId, id);
        JobApplicationStatus target = JobApplicationStatus.of(dto.status());
        String fromStatus = app.getStatus();
        if (target.getCode().equals(fromStatus)) {
            return toVO(app, TimeUtil.nowUtc(), DEFAULT_STALE_DAYS);
        }

        LocalDateTime now = TimeUtil.nowUtc();
        // 条件更新：仅当数据库中的状态仍为读取时的旧状态才生效，否则说明已被并发修改
        int rows = applicationMapper.update(Wrappers.<JobApplication>lambdaUpdate()
                .eq(JobApplication::getId, id)
                .eq(JobApplication::getStatus, fromStatus)
                .set(JobApplication::getStatus, target.getCode())
                .set(JobApplication::getStatusChangedAt, now)
                .set(JobApplication::getUpdatedAt, now));
        if (rows == 0) {
            throw new BizException(ErrorCode.CONFLICT, "投递状态已被其他操作修改，请刷新后重试");
        }

        insertEvent(app, fromStatus, target.getCode(), dto.note(), now);
        return toVO(applicationMapper.selectById(id), now, DEFAULT_STALE_DAYS);
    }

    /**
     * 删除投递记录
     * @param userId 当前登录用户 ID
     * @param id     投递记录 ID
     */
    @Override
    @Transactional
    public void delete(Integer userId, Long id) {
        getWithOwnerCheck(userId, id);
        applicationMapper.deleteById(id);
        eventMapper.delete(Wrappers.<JobApplicationEvent>lambdaQuery()
                .eq(JobApplicationEvent::getApplicationId, id));
    }

    /**
     * 获取看板视图
     * @param userId    当前登录用户 ID
     * @param staleDays 无进展提醒阈值（天）
     * @return 看板数据（各状态列 + 汇总计数）
     */
    @Override
    public JobApplicationBoardVO board(Integer userId, int staleDays) {
        int threshold = normalizeStaleDays(staleDays);
        LocalDateTime now = TimeUtil.nowUtc();
        List<JobApplicationVO> all = selectByUser(userId).stream()
                .map(app -> toVO(app, now, threshold))
                .toList();

        List<JobApplicationBoardColumnVO> columns = new ArrayList<>();
        for (JobApplicationStatus status : JobApplicationStatus.boardOrder()) {
            List<JobApplicationVO> items = all.stream()
                    .filter(vo -> status.getCode().equals(vo.status()))
                    .toList();
            columns.add(new JobApplicationBoardColumnVO(status.getCode(), status.getLabel(),
                    status.getStageOrder(), items));
        }

        int activeCount = (int) all.stream()
                .filter(vo -> {
                    JobApplicationStatus status = JobApplicationStatus.fromCodeOrNull(vo.status());
                    return status != null && !status.isTerminal();
                })
                .count();
        int staleCount = (int) all.stream().filter(JobApplicationVO::stale).count();
        return new JobApplicationBoardVO(columns, all.size(), activeCount, staleCount);
    }

    /**
     * 统计面板
     * @param userId    当前登录用户 ID
     * @param staleDays 无进展提醒阈值（天），当前未参与统计计算
     * @return 统计数据（各状态数量、转化率、平均响应天数、各阶段停留时长）
     */
    @Override
    public JobApplicationStatsVO stats(Integer userId, int staleDays) {
        List<JobApplication> apps = selectByUser(userId);
        List<JobApplicationEvent> events = eventMapper.selectList(Wrappers.<JobApplicationEvent>lambdaQuery()
                .eq(JobApplicationEvent::getUserId, userId)
                .orderByAsc(JobApplicationEvent::getOccurredAt)
                .orderByAsc(JobApplicationEvent::getId));

        int total = apps.size();
        int activeCount = 0;
        int offerCount = 0;
        int rejectedCount = 0;
        int noResponseCount = 0;
        int interviewCount = 0;
        List<Double> responseDays = new ArrayList<>();
        Map<String, List<Double>> stageDurations = new LinkedHashMap<>();

        for (JobApplication app : apps) {
            JobApplicationStatus status = JobApplicationStatus.fromCodeOrNull(app.getStatus());
            if (status != null && !status.isTerminal()) {
                activeCount++;
            }
            if (status == JobApplicationStatus.OFFER) {
                offerCount++;
            } else if (status == JobApplicationStatus.REJECTED) {
                rejectedCount++;
            } else if (status == JobApplicationStatus.NO_RESPONSE) {
                noResponseCount++;
            }
        }

        Map<Long, List<JobApplicationEvent>> grouped = events.stream()
                .collect(Collectors.groupingBy(JobApplicationEvent::getApplicationId,
                        LinkedHashMap::new, Collectors.toList()));

        for (JobApplication app : apps) {
            List<JobApplicationEvent> timeline = grouped.getOrDefault(app.getId(), List.of());
            JobApplicationEvent firstInterview = timeline.stream()
                    .filter(e -> {
                        JobApplicationStatus s = JobApplicationStatus.fromCodeOrNull(e.getToStatus());
                        return s != null && s.isAtOrAfterInterview();
                    })
                    .findFirst()
                    .orElse(null);
            if (firstInterview != null) {
                interviewCount++;
                if (app.getAppliedAt() != null && firstInterview.getOccurredAt() != null) {
                    responseDays.add(daysBetween(app.getAppliedAt(), firstInterview.getOccurredAt()));
                }
            }
            collectStageDurations(timeline, stageDurations);
        }

        List<JobApplicationStatusCountVO> statusCounts = new ArrayList<>();
        for (JobApplicationStatus status : JobApplicationStatus.boardOrder()) {
            int count = (int) apps.stream().filter(a -> status.getCode().equals(a.getStatus())).count();
            statusCounts.add(new JobApplicationStatusCountVO(status.getCode(), status.getLabel(), count));
        }

        List<JobApplicationStageDurationVO> durations = new ArrayList<>();
        for (JobApplicationStatus status : JobApplicationStatus.boardOrder()) {
            List<Double> values = stageDurations.getOrDefault(status.getCode(), List.of());
            if (values.isEmpty()) {
                durations.add(new JobApplicationStageDurationVO(status.getCode(), status.getLabel(), 0, 0, 0));
                continue;
            }
            DoubleSummaryStatistics summary = values.stream().mapToDouble(Double::doubleValue).summaryStatistics();
            durations.add(new JobApplicationStageDurationVO(status.getCode(), status.getLabel(),
                    (int) summary.getCount(), round1(summary.getAverage()), round1(summary.getMax())));
        }

        Double avgResponseDays = responseDays.isEmpty()
                ? null
                : round1(responseDays.stream().mapToDouble(Double::doubleValue).average().orElse(0));

        return new JobApplicationStatsVO(total, activeCount, interviewCount, offerCount,
                rejectedCount, noResponseCount,
                rate(interviewCount, total), rate(offerCount, total), avgResponseDays,
                statusCounts, durations);
    }

    /**
     * 按用户查询投递记录，按投递时间倒序；同一时间以 ID 倒序兜底，保证排序稳定
     */
    private List<JobApplication> selectByUser(Integer userId) {
        return applicationMapper.selectList(Wrappers.<JobApplication>lambdaQuery()
                .eq(JobApplication::getUserId, userId)
                .orderByDesc(JobApplication::getAppliedAt)
                .orderByDesc(JobApplication::getId));
    }

    /**
     * 按 ID 读取并校验归属，不存在抛 40401，越权抛 40301
     */
    private JobApplication getWithOwnerCheck(Integer userId, Long id) {
        JobApplication app = applicationMapper.selectById(id);
        if (app == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "投递记录不存在");
        }
        if (!app.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权限操作该投递记录");
        }
        return app;
    }

    /**
     * 写入状态变更事件
     */
    private void insertEvent(JobApplication app, String fromStatus, String toStatus,
                             String note, LocalDateTime occurredAt) {
        JobApplicationEvent event = new JobApplicationEvent();
        event.setApplicationId(app.getId());
        event.setUserId(app.getUserId());
        event.setFromStatus(fromStatus);
        event.setToStatus(toStatus);
        event.setNote(note);
        event.setOccurredAt(occurredAt);
        eventMapper.insert(event);
    }

    /**
     * 统计每条投递在各阶段的停留天数（相邻事件时间差，末段算到当前时间）
     */
    private void collectStageDurations(List<JobApplicationEvent> timeline,
                                       Map<String, List<Double>> stageDurations) {
        LocalDateTime now = TimeUtil.nowUtc();
        for (int i = 0; i < timeline.size(); i++) {
            JobApplicationEvent current = timeline.get(i);
            LocalDateTime start = current.getOccurredAt();
            LocalDateTime end = i + 1 < timeline.size() ? timeline.get(i + 1).getOccurredAt() : now;
            if (start == null || end == null) {
                continue;
            }
            JobApplicationStatus status = JobApplicationStatus.fromCodeOrNull(current.getToStatus());
            if (status == null) {
                continue;
            }
            stageDurations.computeIfAbsent(status.getCode(), key -> new ArrayList<>())
                    .add(daysBetween(start, end));
        }
    }

    /**
     * 构造看板卡片，附带无进展天数与跟进建议
     */
    private JobApplicationVO toVO(JobApplication app, LocalDateTime now, int staleDays) {
        JobApplicationStatus status = JobApplicationStatus.fromCodeOrNull(app.getStatus());
        String statusCode = status == null ? app.getStatus() : status.getCode();
        String statusLabel = status == null ? app.getStatus() : status.getLabel();

        Integer daysSinceApplied = app.getAppliedAt() == null ? null : (int) daysBetween(app.getAppliedAt(), now);
        Integer daysInStatus = app.getStatusChangedAt() == null ? null : (int) daysBetween(app.getStatusChangedAt(), now);

        boolean terminal = status != null && status.isTerminal();
        boolean stale = !terminal && daysInStatus != null && daysInStatus >= staleDays;
        String reminder = buildReminder(status, stale, daysInStatus);

        return new JobApplicationVO(app.getId(), app.getResumeId(), app.getResumeTitle(),
                app.getCompany(), app.getJobTitle(), app.getJobDescription(),
                statusCode, statusLabel,
                TimeUtil.toInstant(app.getAppliedAt()), TimeUtil.toInstant(app.getStatusChangedAt()),
                daysSinceApplied, daysInStatus, stale, reminder, app.getNote(),
                TimeUtil.toInstant(app.getCreatedAt()), TimeUtil.toInstant(app.getUpdatedAt()));
    }

    /**
     * 生成跟进提醒文案，终态或未超阈值返回 null
     */
    private String buildReminder(JobApplicationStatus status, boolean stale, Integer daysInStatus) {
        if (status == null || status.isTerminal() || !stale) {
            return null;
        }
        if (status == JobApplicationStatus.APPLIED) {
            return "已投递 " + daysInStatus + " 天无回应，建议跟进或标记放弃";
        }
        return "停留在「" + status.getLabel() + "」已 " + daysInStatus + " 天，建议主动联系 HR 确认进度";
    }

    /**
     * 两个时间点之间的天数差，保留一位小数
     */
    private double daysBetween(LocalDateTime start, LocalDateTime end) {
        long minutes = ChronoUnit.MINUTES.between(start, end);
        return round1(Math.max(minutes, 0) / 1440.0);
    }

    /**
     * trim 后为空则返回 null，用于把「空串」归一为「不更新」
     */
    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    /**
     * 归一化提醒阈值，非法值回落默认值
     */
    private int normalizeStaleDays(int staleDays) {
        return staleDays <= 0 ? DEFAULT_STALE_DAYS : staleDays;
    }

    /**
     * 计算百分比转化率，分母为 0 返回 0
     */
    private double rate(int numerator, int denominator) {
        if (denominator <= 0) {
            return 0;
        }
        return round1(numerator * 100.0 / denominator);
    }

    /**
     * 保留一位小数
     */
    private double round1(double value) {
        return Math.round(value * 10) / 10.0;
    }
}