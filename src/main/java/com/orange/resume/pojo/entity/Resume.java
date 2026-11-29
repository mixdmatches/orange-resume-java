package com.orange.resume.pojo.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 简历实体，对应现有库的 resume 表（列名为驼峰命名，content 为 JSON 列）
 */
@Data
@TableName(value = "resume", autoResultMap = true)
public class Resume {

    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    @TableField("userId")
    private Integer userId;

    @TableField("templateId")
    private String templateId;

    private String title;

    @TableField(value = "content", typeHandler = JacksonTypeHandler.class)
    private Map<String, Object> content;

    @TableField(value = "createdAt", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(value = "updatedAt", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}
