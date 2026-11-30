package com.orange.resume.controller;

import com.orange.resume.pojo.dto.CreateJobApplicationDTO;
import com.orange.resume.pojo.dto.UpdateJobApplicationDTO;
import com.orange.resume.pojo.dto.UpdateJobApplicationStatusDTO;
import com.orange.resume.pojo.vo.JobApplicationBoardVO;
import com.orange.resume.pojo.vo.JobApplicationDetailVO;
import com.orange.resume.pojo.vo.JobApplicationStatsVO;
import com.orange.resume.pojo.vo.JobApplicationVO;
import com.orange.resume.security.LoginUser;
import com.orange.resume.service.JobApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 求职流程看板接口
 */
@Tag(name = "求职看板 Job Applications")
@RestController
@RequestMapping("/job-applications")
@RequiredArgsConstructor
public class JobApplicationController {

    private final JobApplicationService jobApplicationService;

    /**
     * 新增投递记录
     * @param loginUser 登录用户上下文，从中取 userId
     * @param dto       投递信息
     * @return 新建的投递卡片
     */
    @Operation(summary = "新增投递记录")
    @PostMapping
    public JobApplicationVO create(@AuthenticationPrincipal LoginUser loginUser,
                                   @Valid @RequestBody CreateJobApplicationDTO dto) {
        return jobApplicationService.create(loginUser.userId(), dto);
    }

    /**
     * 查询投递列表
     * @param loginUser 登录用户上下文，从中取 userId
     * @param staleDays 无进展提醒阈值（天），默认 14
     * @return 按投递时间倒序的投递卡片列表
     */
    @Operation(summary = "投递列表")
    @GetMapping
    public List<JobApplicationVO> list(@AuthenticationPrincipal LoginUser loginUser,
                                       @RequestParam(value = "staleDays", defaultValue = "14") int staleDays) {
        return jobApplicationService.list(loginUser.userId(), staleDays);
    }

    /**
     * 获取看板视图
     * @param loginUser 登录用户上下文，从中取 userId
     * @param staleDays 无进展提醒阈值（天），默认 14
     * @return 看板数据（各状态列 + 汇总计数）
     */
    @Operation(summary = "看板视图（按状态分列）")
    @GetMapping("/board")
    public JobApplicationBoardVO board(@AuthenticationPrincipal LoginUser loginUser,
                                       @RequestParam(value = "staleDays", defaultValue = "14") int staleDays) {
        return jobApplicationService.board(loginUser.userId(), staleDays);
    }

    /**
     * 获取统计面板
     * @param loginUser 登录用户上下文，从中取 userId
     * @param staleDays 无进展提醒阈值（天），默认 14
     * @return 统计数据
     */
    @Operation(summary = "统计面板（转化率、响应时间、阶段停留时长）")
    @GetMapping("/stats")
    public JobApplicationStatsVO stats(@AuthenticationPrincipal LoginUser loginUser,
                                       @RequestParam(value = "staleDays", defaultValue = "14") int staleDays) {
        return jobApplicationService.stats(loginUser.userId(), staleDays);
    }

    /**
     * 获取投递详情
     * @param loginUser 登录用户上下文，从中取 userId
     * @param id        投递记录 ID
     * @param staleDays 无进展提醒阈值（天），默认 14
     * @return 投递卡片与时间线
     */
    @Operation(summary = "投递详情（含时间线）")
    @GetMapping("/{id}")
    public JobApplicationDetailVO detail(@AuthenticationPrincipal LoginUser loginUser,
                                         @PathVariable("id") Long id,
                                         @RequestParam(value = "staleDays", defaultValue = "14") int staleDays) {
        return jobApplicationService.detail(loginUser.userId(), id, staleDays);
    }

    /**
     * 更新投递信息
     * @param loginUser 登录用户上下文，从中取 userId
     * @param id        投递记录 ID
     * @param dto       待更新字段
     * @return 更新后的投递卡片
     */
    @Operation(summary = "更新投递信息（不改状态）")
    @PutMapping("/{id}")
    public JobApplicationVO update(@AuthenticationPrincipal LoginUser loginUser,
                                   @PathVariable("id") Long id,
                                   @Valid @RequestBody UpdateJobApplicationDTO dto) {
        return jobApplicationService.update(loginUser.userId(), id, dto);
    }

    /**
     * 变更投递状态
     * @param loginUser 登录用户上下文，从中取 userId
     * @param id        投递记录 ID
     * @param dto       目标状态与备注
     * @return 变更后的投递卡片
     */
    @Operation(summary = "变更投递状态（看板拖拽）")
    @PutMapping("/{id}/status")
    public JobApplicationVO changeStatus(@AuthenticationPrincipal LoginUser loginUser,
                                         @PathVariable("id") Long id,
                                         @Valid @RequestBody UpdateJobApplicationStatusDTO dto) {
        return jobApplicationService.changeStatus(loginUser.userId(), id, dto);
    }

    /**
     * 删除投递记录
     * @param loginUser 登录用户上下文，从中取 userId
     * @param id        投递记录 ID
     * @return 固定返回 { success: true }
     */
    @Operation(summary = "删除投递记录")
    @DeleteMapping("/{id}")
    public Map<String, Boolean> delete(@AuthenticationPrincipal LoginUser loginUser,
                                       @PathVariable("id") Long id) {
        jobApplicationService.delete(loginUser.userId(), id);
        return Map.of("success", true);
    }
}