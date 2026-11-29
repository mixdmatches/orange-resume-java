package com.orange.resume.controller;

import com.orange.resume.common.result.PageResult;
import com.orange.resume.pojo.dto.CreateResumeDTO;
import com.orange.resume.pojo.dto.DeleteBatchResumeDTO;
import com.orange.resume.pojo.dto.UpdateResumeDTO;
import com.orange.resume.pojo.vo.ResumeDuplicateVO;
import com.orange.resume.pojo.vo.ResumeIdVO;
import com.orange.resume.pojo.vo.ResumeSummaryVO;
import com.orange.resume.pojo.vo.ResumeUpdateResultVO;
import com.orange.resume.security.LoginUser;
import com.orange.resume.service.ResumeService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;


@Tag(name = "简历 Resumes")
@RestController
@RequestMapping("/resumes")
@RequiredArgsConstructor
public class ResumeController {

    private final ResumeService resumeService;

    @Operation(summary = "创建一份新简历")
    @PostMapping
    public ResumeIdVO create(@AuthenticationPrincipal LoginUser loginUser,
                             @Valid @RequestBody CreateResumeDTO dto) {
        return resumeService.create(loginUser.userId(), dto);
    }

    @Operation(summary = "获取我的简历列表（不含 content）")
    @GetMapping
    public PageResult<ResumeSummaryVO> list(@AuthenticationPrincipal LoginUser loginUser) {
        return resumeService.list(loginUser.userId());
    }

    @Operation(summary = "获取一份简历的完整详情")
    @GetMapping("/{id}")
    public Map<String, Object> detail(@AuthenticationPrincipal LoginUser loginUser,
                                      @PathVariable("id") String id) {
        return resumeService.detail(loginUser.userId(), id);
    }

    @Operation(summary = "全量更新一份简历")
    @PutMapping("/{id}")
    public ResumeUpdateResultVO update(@AuthenticationPrincipal LoginUser loginUser,
                                       @PathVariable("id") String id,
                                       @Valid @RequestBody UpdateResumeDTO dto) {
        return resumeService.update(loginUser.userId(), id, dto);
    }

    @Operation(summary = "删除一份简历（硬删除）")
    @DeleteMapping("/{id}")
    public Map<String, Boolean> delete(@AuthenticationPrincipal LoginUser loginUser,
                                       @PathVariable("id") String id) {
        resumeService.delete(loginUser.userId(), id);
        return Map.of("success", true);
    }

    @Operation(summary = "删除多份简历（硬删除）")
    @DeleteMapping("/batch")
    public Map<String, Boolean> deleteBatch(@AuthenticationPrincipal LoginUser loginUser,
                                            @RequestBody DeleteBatchResumeDTO dto) {
        resumeService.deleteBatch(loginUser.userId(), dto.ids());
        return Map.of("success", true);
    }

    @Operation(summary = "复制一份简历")
    @PostMapping("/{id}/duplicate")
    public ResumeDuplicateVO duplicate(@AuthenticationPrincipal LoginUser loginUser,
                                       @PathVariable("id") String id) {
        return resumeService.duplicate(loginUser.userId(), id);
    }
}
