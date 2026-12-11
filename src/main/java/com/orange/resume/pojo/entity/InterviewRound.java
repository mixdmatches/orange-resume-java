package com.orange.resume.pojo.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 面试轮次实体，对应 interview_round 表。
 *
 * <p>面试的题目、作答、考察维度、token 用量等「业务数据」
 * 独立成表，不再寄生在 ai_session_message 的 kind 枚举与 extra JSON 中。
 * ai_session_message 回归纯聊天对话流语义。
 */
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
    private LocalDateTime createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
