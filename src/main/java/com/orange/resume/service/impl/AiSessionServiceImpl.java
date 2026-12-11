package com.orange.resume.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.orange.resume.common.exception.BizException;
import com.orange.resume.common.result.ErrorCode;
import com.orange.resume.mapper.AiSessionMapper;
import com.orange.resume.mapper.AiSessionMessageMapper;
import com.orange.resume.mapper.InterviewSessionMapper;
import com.orange.resume.pojo.dto.CreateSessionDTO;
import com.orange.resume.pojo.dto.UpdateSessionDTO;
import com.orange.resume.pojo.entity.AiSession;
import com.orange.resume.pojo.entity.AiSessionMessage;
import com.orange.resume.pojo.entity.InterviewSession;
import com.orange.resume.pojo.vo.MessageListVO;
import com.orange.resume.pojo.vo.MessageVO;
import com.orange.resume.pojo.vo.SessionInterviewVO;
import com.orange.resume.pojo.vo.SessionListVO;
import com.orange.resume.pojo.vo.SessionVO;
import com.orange.resume.security.LoginUser;
import com.orange.resume.service.AiSessionService;
import com.orange.resume.utils.TimeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AiSessionServiceImpl implements AiSessionService {

    private static final String DEFAULT_TITLE = "新对话";
    private static final String DELETED = "deleted";

    private final AiSessionMapper sessionMapper;
    private final AiSessionMessageMapper messageMapper;
    private final InterviewSessionMapper interviewMapper;

    @Override
    public SessionVO createSession(CreateSessionDTO dto) {
        AiSession session = new AiSession();
        session.setUserId(LoginUser.current().userId());
        session.setResumeId(dto.resumeId());
        session.setType(dto.type());
        session.setTitle(dto.title() == null || dto.title().isBlank() ? DEFAULT_TITLE : dto.title().trim());
        session.setStatus("active");
        sessionMapper.insert(session);
        return toSessionVO(session, null, null);
    }

    @Override
    public SessionListVO listSessions(String resumeId, String type, int page, int pageSize) {
        Integer userId = LoginUser.current().userId();
        var query = Wrappers.<AiSession>lambdaQuery()
                .eq(AiSession::getUserId, userId)
                .eq(AiSession::getResumeId, resumeId)
                .ne(AiSession::getStatus, DELETED);
        if (type != null && !type.isBlank()) {
            query.eq(AiSession::getType, type);
        }
        query.orderByDesc(AiSession::getUpdatedAt);

        long total = sessionMapper.selectCount(Wrappers.<AiSession>lambdaQuery()
                .eq(AiSession::getUserId, userId)
                .eq(AiSession::getResumeId, resumeId)
                .ne(AiSession::getStatus, DELETED)
                .eq(type != null && !type.isBlank(), AiSession::getType, type));

        List<AiSession> rows = sessionMapper.selectList(query.last(
                "LIMIT " + pageSize + " OFFSET " + ((page - 1) * pageSize)));
        Map<Long, Integer> countMap = countMessagesBySessions(rows);
        List<SessionVO> list = rows.stream()
                .map(row -> toSessionVO(row, countMap.getOrDefault(row.getId(), 0), null))
                .toList();
        return new SessionListVO(list, total, page, pageSize);
    }

    @Override
    public List<SessionVO> listAllChatSessions(String resumeId) {
        Integer userId = LoginUser.current().userId();
        List<AiSession> rows = sessionMapper.selectList(Wrappers.<AiSession>lambdaQuery()
                .eq(AiSession::getUserId, userId)
                .eq(AiSession::getResumeId, resumeId)
                .ne(AiSession::getStatus, DELETED)
                .eq(AiSession::getType, "chat")
                .orderByDesc(AiSession::getUpdatedAt));
        Map<Long, Integer> countMap = countMessagesBySessions(rows);
        return rows.stream()
                .map(row -> toSessionVO(row, countMap.getOrDefault(row.getId(), 0), null))
                .toList();
    }

    @Override
    public SessionVO getSession(Long id) {
        AiSession session = findOwnedSession(id);
        InterviewSession interview = interviewMapper.selectById(id);
        return toSessionVO(session, null, interview);
    }

    @Override
    public SessionVO updateSession(Long id, UpdateSessionDTO dto) {
        if ((dto.title() == null || dto.title().isBlank()) && (dto.status() == null || dto.status().isBlank())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "至少提供 title 或 status 中的一个更新字段");
        }
        AiSession session = findOwnedSession(id);
        if (dto.title() != null && !dto.title().isBlank()) {
            session.setTitle(dto.title().trim());
        }
        if (dto.status() != null && !dto.status().isBlank()) {
            session.setStatus(dto.status());
        }
        sessionMapper.updateById(session);
        InterviewSession interview = interviewMapper.selectById(id);
        return toSessionVO(sessionMapper.selectById(id), null, interview);
    }

    @Override
    public void deleteSession(Long id) {
        findOwnedSession(id);
        AiSession session = new AiSession();
        session.setId(id);
        session.setStatus(DELETED);
        sessionMapper.updateById(session);
    }

    @Override
    public MessageListVO listMessages(Long id, Long beforeId, int limit) {
        findOwnedSession(id);
        var query = Wrappers.<AiSessionMessage>lambdaQuery()
                .eq(AiSessionMessage::getSessionId, id)
                .lt(beforeId != null, AiSessionMessage::getId, beforeId)
                .orderByDesc(AiSessionMessage::getId)
                .last("LIMIT " + (limit + 1));
        List<AiSessionMessage> rows = messageMapper.selectList(query);

        boolean hasMore = rows.size() > limit;
        List<AiSessionMessage> page = hasMore ? rows.subList(0, limit) : rows;
        List<MessageVO> list = page.stream().map(this::toMessageVO).toList();
        String nextCursor = hasMore && !page.isEmpty()
                ? String.valueOf(page.get(page.size() - 1).getId()) : null;
        return new MessageListVO(list, hasMore, nextCursor);
    }

    /**
     * 校验会话归属与状态，不存在/已删除抛 40401
     */
    @Override
    public AiSession findOwnedSession(Long id) {
        Integer userId = LoginUser.current().userId();
        AiSession session = sessionMapper.selectById(id);
        if (session == null || !session.getUserId().equals(userId) || DELETED.equals(session.getStatus())) {
            throw new BizException(ErrorCode.NOT_FOUND, "会话不存在");
        }
        return session;
    }

    /**
     * 批量统计一批会话各自的消息数，返回 sessionId -> 消息数。
     * 空列表直接返回空 Map，避免 IN () 空集合报错。
     */
    private Map<Long, Integer> countMessagesBySessions(List<AiSession> sessions) {
        if (sessions.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> sessionIds = sessions.stream().map(AiSession::getId).toList();
        return messageMapper.countBySessionIds(sessionIds).stream().collect(Collectors.toMap(
                row -> ((Number) row.get("sessionId")).longValue(),
                row -> ((Number) row.get("cnt")).intValue()));
    }

    /**
     * 会话实体转 VO
     */
    private SessionVO toSessionVO(AiSession session, Integer messageCount, InterviewSession interview) {
        SessionInterviewVO interviewVO = interview == null ? null : new SessionInterviewVO(
                interview.getResumeText(), interview.getJobTitle(), interview.getDifficulty(),
                interview.getCategory(), interview.getTotalScore(), interview.getSummary(),
                interview.getDurationSec());
        return new SessionVO(
                String.valueOf(session.getId()), session.getResumeId(), session.getUserId(),
                session.getType(), session.getTitle(), session.getStatus(), messageCount, interviewVO,
                TimeUtil.toInstant(session.getCreatedAt()), TimeUtil.toInstant(session.getUpdatedAt()));
    }

    /**
     * 消息实体转 VO
     */
    private MessageVO toMessageVO(AiSessionMessage message) {
        return new MessageVO(
                String.valueOf(message.getId()), String.valueOf(message.getSessionId()),
                message.getRole(), message.getKind(), message.getContent(),
                message.getPromptTokens(), message.getCompletionTokens(),
                message.getToolCalls(), message.getStreamStatus(),
                message.getErrorMessage(), TimeUtil.toInstant(message.getCreatedAt()));
    }
}
