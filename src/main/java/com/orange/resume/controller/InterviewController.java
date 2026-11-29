package com.orange.resume.controller;

import com.orange.resume.pojo.dto.AnswerRequest;
import com.orange.resume.pojo.dto.CreateInterviewDTO;
import com.orange.resume.pojo.vo.InterviewListVO;
import com.orange.resume.security.LoginUser;
import com.orange.resume.service.InterviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
@RestController
@RequestMapping("/interviews")
@RequiredArgsConstructor
public class InterviewController {

    private final InterviewService interviewService;

    @Operation(summary = "创建面试会话")
    @PostMapping
    public Map<String, Object> create(@AuthenticationPrincipal LoginUser loginUser,
                                      @Valid @RequestBody CreateInterviewDTO dto) {
        return interviewService.createInterview(loginUser.userId(), dto);
    }

    @Operation(summary = "面试列表（分页）")
    @GetMapping
    public InterviewListVO list(@AuthenticationPrincipal LoginUser loginUser,
                                @RequestParam(value = "page", defaultValue = "1") int page,
                                @RequestParam(value = "pageSize", defaultValue = "20") int pageSize) {
        return interviewService.listInterviews(loginUser.userId(), page, pageSize);
    }

    @Operation(summary = "面试详情（含题目、答案、评分）")
    @GetMapping("/{id}")
    public Map<String, Object> detail(@AuthenticationPrincipal LoginUser loginUser,
                                      @PathVariable("id") Long id) {
        return interviewService.getInterview(loginUser.userId(), id);
    }

    @Operation(summary = "软删除面试")
    @DeleteMapping("/{id}")
    public Map<String, Boolean> delete(@AuthenticationPrincipal LoginUser loginUser,
                                       @PathVariable("id") Long id) {
        interviewService.deleteInterview(loginUser.userId(), id);
        return Map.of("success", true);
    }

    @Operation(summary = "（SSE 流式）开始面试，生成第一题")
    @PostMapping(value = "/{id}/start", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter start(@AuthenticationPrincipal LoginUser loginUser,
                            @PathVariable("id") Long id) {
        return interviewService.startInterview(loginUser.userId(), id);
    }

    @Operation(summary = "提交当前题的回答（非流式）")
    @PostMapping("/{id}/answer")
    public Map<String, Object> answer(@AuthenticationPrincipal LoginUser loginUser,
                                      @PathVariable("id") Long id,
                                      @Valid @RequestBody AnswerRequest dto) {
        return interviewService.submitAnswer(loginUser.userId(), id, dto.content());
    }

    @Operation(summary = "（SSE 流式）获取下一题或生成总结")
    @PostMapping(value = "/{id}/ask", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter ask(@AuthenticationPrincipal LoginUser loginUser,
                          @PathVariable("id") Long id) {
        return interviewService.askNext(loginUser.userId(), id);
    }

    @Operation(summary = "（SSE 流式）提前结束面试，生成总结评分")
    @PostMapping(value = "/{id}/finish", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter finish(@AuthenticationPrincipal LoginUser loginUser,
                             @PathVariable("id") Long id) {
        return interviewService.finishInterview(loginUser.userId(), id);
    }
}
