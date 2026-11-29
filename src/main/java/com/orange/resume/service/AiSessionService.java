package com.orange.resume.service;

import com.orange.resume.pojo.dto.CreateSessionDTO;
import com.orange.resume.pojo.entity.AiSession;
import com.orange.resume.pojo.dto.UpdateSessionDTO;
import com.orange.resume.pojo.vo.MessageListVO;
import com.orange.resume.pojo.vo.SessionListVO;
import com.orange.resume.pojo.vo.SessionVO;

import java.util.List;

/**
 * AI 会话业务接口
 */
public interface AiSessionService {

    /** 创建 chat 会话 */
    SessionVO createSession(Integer userId, CreateSessionDTO dto);

    /** 分页查询会话列表（排除软删除） */
    SessionListVO listSessions(Integer userId, String resumeId, String type, int page, int pageSize);

    /** 查询某简历的全部 chat 会话 */
    List<SessionVO> listAllChatSessions(Integer userId, String resumeId);

    /** 查询会话详情（含面试扩展） */
    SessionVO getSession(Integer userId, Long id);

    /** 更新会话（重命名 / 归档恢复） */
    SessionVO updateSession(Integer userId, Long id, UpdateSessionDTO dto);

    /** 软删除会话 */
    void deleteSession(Integer userId, Long id);

    /** 游标分页拉取会话消息（倒序） */
    MessageListVO listMessages(Integer userId, Long id, Long beforeId, int limit);

    /** 校验会话归属（不存在/已删除抛 40401），供流式服务复用 */
    AiSession findOwnedSession(Integer userId, Long id);
}
