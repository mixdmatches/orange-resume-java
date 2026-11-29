package com.orange.resume.pojo.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户 AI 偏好实体，对应 ai_preference 表（主键即 userId）
 */
@Data
@TableName("ai_preference")
public class AiPreference {

    @TableId(type = IdType.INPUT)
    private Integer userId;

    private String selectedProviderId;

    private String polishPrompt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
