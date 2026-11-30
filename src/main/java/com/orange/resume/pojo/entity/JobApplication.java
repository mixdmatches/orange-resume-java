package com.orange.resume.pojo.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 投递记录实体，对应 job_application 表（列名为驼峰命名）
 */
@Data
@TableName("job_application")
public class JobApplication {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("userId")
    private Integer userId;

    /** 关联的简历版本，可为空 */
    @TableField("resumeId")
    private String resumeId;

    /** 简历标题快照，简历被删除后看板仍可展示 */
    @TableField("resumeTitle")
    private String resumeTitle;

    private String company;

    @TableField("jobTitle")
    private String jobTitle;

    /** 目标岗位 JD 原文 */
    @TableField("jobDescription")
    private String jobDescription;

    /** 当前状态码，见 JobApplicationStatus */
    private String status;

    /** 投递日期 */
    @TableField("appliedAt")
    private LocalDateTime appliedAt;

    /** 进入当前状态的时间，用于计算无进展天数 */
    @TableField("statusChangedAt")
    private LocalDateTime statusChangedAt;

    private String note;

    @TableField(value = "createdAt", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(value = "updatedAt", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}