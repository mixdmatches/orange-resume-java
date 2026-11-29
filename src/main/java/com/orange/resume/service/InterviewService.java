package com.orange.resume.service;

import com.orange.resume.pojo.dto.CreateInterviewDTO;
import com.orange.resume.pojo.vo.InterviewListVO;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

/**
 * 面试会话业务接口
 */
public interface InterviewService {

    /** 创建面试会话 */
    Map<String, Object> createInterview(Integer userId, CreateInterviewDTO dto);

    /** 面试列表（分页） */
    InterviewListVO listInterviews(Integer userId, int page, int pageSize);

    /** 面试详情（含题目、答案、评分、总结） */
    Map<String, Object> getInterview(Integer userId, Long id);

    /** 软删除面试 */
    void deleteInterview(Integer userId, Long id);

    /** 开始面试：记录开始时间并流式出第一题（SSE） */
    SseEmitter startInterview(Integer userId, Long id);

    /** 提交答案（非流式），返回当前轮次与是否最后一题 */
    Map<String, Object> submitAnswer(Integer userId, Long id, String content);

    /** 获取下一题或总结（SSE 流式，根据轮次自动路由） */
    SseEmitter askNext(Integer userId, Long id);

    /** 提前结束面试，生成总结评分（SSE 流式） */
    SseEmitter finishInterview(Integer userId, Long id);
}
