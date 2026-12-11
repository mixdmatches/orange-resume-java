package com.orange.resume.pojo.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI 会话消息实体，对应 ai_session_message 表
 */
@Data
@TableName(value = "ai_session_message", autoResultMap = true)
public class AiSessionMessage {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long sessionId;

    /** system / user / assistant */
    private String role;

    /** normal（普通聊天消息，面试问答已迁移至 interview_round 表） */
    private String kind;

    private String content;

    private Integer promptTokens;

    private Integer completionTokens;

    @TableField(typeHandler = JacksonTypeHandler.class)
    private Object toolCalls;

    /** streaming / done / failed */
    private String streamStatus;

    private String errorMessage;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}
