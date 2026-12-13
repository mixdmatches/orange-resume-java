package com.orange.resume.pojo.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.Instant;

/** 面试轮次实体，对应 interview_round 表 */
@Data
@TableName("interview_round")
public class InterviewRound {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 关联 ai_session.id（面试会话 ID） */
    private Long sessionId;

    /** 第几轮，从 1 开始 */
    private Integer roundIndex;

    /** 本轮考察维度名称 */
    private String dimension;

    /** 题目文本 */
    private String question;

    /** 候选人作答文本 */
    private String answer;

    /** 出题调用的输入 token 数 */
    private Integer promptTokens;

    /** 出题调用的输出 token 数 */
    private Integer completionTokens;

    @TableField(fill = FieldFill.INSERT)
    private Instant createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Instant updatedAt;
}
