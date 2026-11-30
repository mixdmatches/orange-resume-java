package com.orange.resume.service;

import com.orange.resume.pojo.dto.CreateJobApplicationDTO;
import com.orange.resume.pojo.dto.UpdateJobApplicationDTO;
import com.orange.resume.pojo.dto.UpdateJobApplicationStatusDTO;
import com.orange.resume.pojo.vo.JobApplicationBoardVO;
import com.orange.resume.pojo.vo.JobApplicationDetailVO;
import com.orange.resume.pojo.vo.JobApplicationStatsVO;
import com.orange.resume.pojo.vo.JobApplicationVO;

import java.util.List;

/**
 * 求职流程看板业务接口
 */
public interface JobApplicationService {

    /**
     * 新增投递记录
     */
    JobApplicationVO create(Integer userId, CreateJobApplicationDTO dto);

    /**
     * 查询当前用户的投递列表
     */
    List<JobApplicationVO> list(Integer userId, int staleDays);

    /**
     * 看板视图：把投递记录按状态分列
     */
    JobApplicationBoardVO board(Integer userId, int staleDays);

    /**
     * 统计面板：转化率、平均响应时间、各阶段停留时长
     */
    JobApplicationStatsVO stats(Integer userId, int staleDays);

    /**
     * 查询单条投递详情
     */
    JobApplicationDetailVO detail(Integer userId, Long id, int staleDays);

    /**
     * 更新投递基础信息（不改变状态）
     */
    JobApplicationVO update(Integer userId, Long id, UpdateJobApplicationDTO dto);

    /**
     * 变更投递状态并记录时间线事件
     */
    JobApplicationVO changeStatus(Integer userId, Long id, UpdateJobApplicationStatusDTO dto);

    /**
     * 删除投递记录
     */
    void delete(Integer userId, Long id);
}