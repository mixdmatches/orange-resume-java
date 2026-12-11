package com.orange.resume.pojo.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 面试会话扩展实体，对应 interview_session 表（主键即 sessionId）
 */
@Data
@TableName(value = "interview_session", autoResultMap = true)
public class InterviewSession {

    @TableId(type = IdType.INPUT)
    private Long sessionId;

    private String resumeText;

    private String jobTitle;

    /** easy / medium / hard */
    private String difficulty;

    private String category;

    private Integer questionCount;

    private String jobDescription;

    /** created / asking_question / waiting_answer / ... / finished（表列为驼峰 currentStep） */
    @TableField("currentStep")
    private String currentStep;

    /** 当前轮次（表列为驼峰 currentRound） */
    @TableField("currentRound")
    private Integer currentRound;

    private LocalDateTime startedAt;

    private BigDecimal totalScore;

    private String summary;

    @TableField(typeHandler = JacksonTypeHandler.class)
    private Map<String, Object> scoreDetail;

    /** 考察计划（大纲）：维度 + 知识点 + 目标难度，面试开始时生成 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private Map<String, Object> plan;

    /** 已覆盖的维度列表，逐轮写回，用于保证覆盖度可评估、可复现 */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> coveredDimensions;

    private Integer durationSec;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
