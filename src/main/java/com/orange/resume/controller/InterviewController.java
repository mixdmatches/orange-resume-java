package com.orange.resume.controller;

import com.orange.resume.common.result.Result;
import com.orange.resume.pojo.dto.CreateInterviewDTO;
import com.orange.resume.pojo.vo.InterviewListVO;
import com.orange.resume.service.InterviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

/**
 * 面试会话接口
 */
@Tag(name = "面试 Interview")
@Validated
@RestController
@RequestMapping("/interviews")
@RequiredArgsConstructor
public class InterviewController {

    private final InterviewService interviewService;

    @Operation(summary = "创建面试会话")
    @PostMapping
    public Result<Map<String, Object>> create(@Valid @RequestBody CreateInterviewDTO dto) {
        return Result.success(interviewService.createInterview(dto));
    }

    @Operation(summary = "面试列表（分页）")
    @GetMapping
    public Result<InterviewListVO> list(@RequestParam(value = "page", defaultValue = "1") int page,
                                        @RequestParam(value = "pageSize", defaultValue = "20") int pageSize) {
        return Result.success(interviewService.listInterviews(page, pageSize));
    }

    @Operation(summary = "面试详情（含题目、答案、评分）")
    @GetMapping("/{id}")
    public Result<Map<String, Object>> detail(@PathVariable("id") Long id) {
        return Result.success(interviewService.getInterview(id));
    }

    @Operation(summary = "软删除面试")
    @DeleteMapping("/{id}")
    public Result<Map<String, Boolean>> delete(@PathVariable("id") Long id) {
        interviewService.deleteInterview(id);
        return Result.success(Map.of("success", true));
    }

    @Operation(summary = "（SSE 流式）开始面试，生成第一题")
    @PostMapping(value = "/{id}/start", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter start(@PathVariable("id") Long id) {
        return interviewService.startInterview(id);
    }

    @Operation(summary = "提交当前题的回答（非流式）")
    @PostMapping("/{id}/answer")
    public Result<Map<String, Object>> answer(@PathVariable("id") Long id,
                                              @NotBlank(message = "回答内容不能为空") @RequestBody String content) {
        return Result.success(interviewService.submitAnswer(id, content));
    }

    @Operation(summary = "（SSE 流式）获取下一题或生成总结")
    @PostMapping(value = "/{id}/ask", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter ask(@PathVariable("id") Long id) {
        return interviewService.askNext(id);
    }

    @Operation(summary = "（SSE 流式）提前结束面试，生成总结评分")
    @PostMapping(value = "/{id}/finish", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter finish(@PathVariable("id") Long id) {
        return interviewService.finishInterview(id);
    }
}