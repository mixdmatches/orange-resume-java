package com.orange.resume.service;

import com.orange.resume.common.result.PageResult;
import com.orange.resume.pojo.dto.CreateResumeDTO;
import com.orange.resume.pojo.dto.UpdateResumeDTO;
import com.orange.resume.pojo.vo.ResumeDuplicateVO;
import com.orange.resume.pojo.vo.ResumeIdVO;
import com.orange.resume.pojo.vo.ResumeSummaryVO;
import com.orange.resume.pojo.vo.ResumeUpdateResultVO;

import java.util.List;
import java.util.Map;

/**
 * 简历业务接口
 */
public interface ResumeService {

    /** 创建简历，前端可传 id，未传则后端生成 */
    ResumeIdVO create(Integer userId, CreateResumeDTO dto);

    /** 获取当前用户简历列表（按更新时间倒序，不含 content） */
    PageResult<ResumeSummaryVO> list(Integer userId);

    /** 获取单份简历详情，content 平铺后覆盖元字段 */
    Map<String, Object> detail(Integer userId, String resumeId);

    /** 全量更新简历 */
    ResumeUpdateResultVO update(Integer userId, String resumeId, UpdateResumeDTO dto);

    /** 删除单份简历（硬删除） */
    void delete(Integer userId, String resumeId);

    /** 批量删除简历（只删属于当前用户的） */
    void deleteBatch(Integer userId, List<String> ids);

    /** 复制简历，title 加「副本」后缀 */
    ResumeDuplicateVO duplicate(Integer userId, String resumeId);
}
