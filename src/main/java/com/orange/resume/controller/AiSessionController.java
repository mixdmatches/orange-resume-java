package com.orange.resume.controller;

import com.orange.resume.common.result.Result;
import com.orange.resume.pojo.dto.CreateSessionDTO;
import com.orange.resume.pojo.dto.UpdateSessionDTO;
import com.orange.resume.pojo.vo.MessageListVO;
import com.orange.resume.pojo.vo.SessionListVO;
import com.orange.resume.pojo.vo.SessionVO;
import com.orange.resume.service.AiSessionService;
import com.orange.resume.service.ChatStreamService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

/**
 * AI 会话接口
 */
@Tag(name = "AI 会话")
@RestController
@RequestMapping("/ai-sessions")
@RequiredArgsConstructor
public class AiSessionController {

    private final AiSessionService aiSessionService;
    private final ChatStreamService chatStreamService;

    @Operation(summary = "创建 chat 会话")
    @PostMapping
    public Result<SessionVO> create(@Valid @RequestBody CreateSessionDTO dto) {
        return Result.success(aiSessionService.createSession(dto));
    }

    @Operation(summary = "分页查询会话列表")
    @GetMapping
    public Result<SessionListVO> list(@RequestParam("resumeId") String resumeId,
                                      @RequestParam(value = "type", required = false) String type,
                                      @RequestParam(value = "page", defaultValue = "1") int page,
                                      @RequestParam(value = "pageSize", defaultValue = "20") int pageSize) {
        return Result.success(aiSessionService.listSessions(resumeId, type, page, pageSize));
    }

    @Operation(summary = "查询某简历的全部 chat 会话")
    @GetMapping("/chat/{resumeId}")
    public Result<List<SessionVO>> listChat(@PathVariable("resumeId") String resumeId) {
        return Result.success(aiSessionService.listAllChatSessions(resumeId));
    }

    @Operation(summary = "查询会话详情")
    @GetMapping("/{id}")
    public Result<SessionVO> detail(@PathVariable("id") Long id) {
        return Result.success(aiSessionService.getSession(id));
    }

    @Operation(summary = "更新会话（重命名 / 归档恢复）")
    @PatchMapping("/{id}")
    public Result<SessionVO> update(@PathVariable("id") Long id,
                                   @RequestBody UpdateSessionDTO dto) {
        return Result.success(aiSessionService.updateSession(id, dto));
    }

    @Operation(summary = "软删除会话")
    @DeleteMapping("/{id}")
    public Result<Map<String, Boolean>> delete(@PathVariable("id") Long id) {
        aiSessionService.deleteSession(id);
        return Result.success(Map.of("success", true));
    }

    @Operation(summary = "游标分页拉取会话消息")
    @GetMapping("/{id}/messages")
    public Result<MessageListVO> messages(@PathVariable("id") Long id,
                                          @RequestParam(value = "beforeId", required = false) Long beforeId,
                                          @RequestParam(value = "limit", defaultValue = "30") int limit) {
        return Result.success(aiSessionService.listMessages(id, beforeId, limit));
    }

    @Operation(summary = "（SSE 流式）在会话中发送消息，获取 AI 回复")
    @PostMapping(value = "/{id}/send-message", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter sendMessage(@PathVariable("id") Long id,
                                  @Valid @RequestBody SendMessageBody body) {
        return chatStreamService.sendMessage(id, body.content());
    }

    /** 发送消息请求体（简历由模型调用工具获取，前端只需传消息内容） */
    public record SendMessageBody(@NotBlank(message = "消息内容不能为空") String content) {
    }
}