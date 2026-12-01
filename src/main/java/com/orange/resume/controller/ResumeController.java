package com.orange.resume.controller;

import com.orange.resume.common.result.PageResult;
import com.orange.resume.common.result.Result;
import com.orange.resume.pojo.dto.CreateResumeDTO;
import com.orange.resume.pojo.dto.DeleteBatchResumeDTO;
import com.orange.resume.pojo.dto.UpdateResumeDTO;
import com.orange.resume.pojo.vo.ResumeDuplicateVO;
import com.orange.resume.pojo.vo.ResumeIdVO;
import com.orange.resume.pojo.vo.ResumeSummaryVO;
import com.orange.resume.pojo.vo.ResumeUpdateResultVO;
import com.orange.resume.service.ResumeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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
    public Result<ResumeIdVO> create(@Valid @RequestBody CreateResumeDTO dto) {
        return Result.success(resumeService.create(dto));
    }

    @Operation(summary = "获取我的简历列表（不含 content）")
    @GetMapping
    public Result<PageResult<ResumeSummaryVO>> list() {
        return Result.success(resumeService.list());
    }

    @Operation(summary = "获取一份简历的完整详情")
    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable("id") String id) {
        return Result.success(resumeService.detail(id));
    }

    @Operation(summary = "全量更新一份简历")
    @PutMapping("/{id}")
    public Result<ResumeUpdateResultVO> update(@PathVariable("id") String id,
                                               @Valid @RequestBody UpdateResumeDTO dto) {
        return Result.success(resumeService.update(id, dto));
    }

    @Operation(summary = "删除一份简历（硬删除）")
    @DeleteMapping("/{id}")
    public Result<Map<String, Boolean>> delete(@PathVariable("id") String id) {
        resumeService.delete(id);
        return Result.success(Map.of("success", true));
    }

    @Operation(summary = "删除多份简历（硬删除）")
    @DeleteMapping("/batch")
    public Result<Map<String, Boolean>> deleteBatch(@RequestBody DeleteBatchResumeDTO dto) {
        resumeService.deleteBatch(dto.ids());
        return Result.success(Map.of("success", true));
    }

    @Operation(summary = "复制一份简历")
    @PostMapping("/{id}/duplicate")
    public Result<ResumeDuplicateVO> duplicate(@PathVariable("id") String id) {
        return Result.success(resumeService.duplicate(id));
    }
}
