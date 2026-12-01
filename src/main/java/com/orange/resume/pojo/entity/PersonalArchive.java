package com.orange.resume.pojo.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 个人档案实体，对应 personal_archive 表（列名驼峰，basic/educations 为 JSON 列）
 * 每个用户唯一一份，靠 userId 唯一索引保证
 */
@Data
@TableName(value = "personal_archive", autoResultMap = true)
public class PersonalArchive {

    @TableId(type = IdType.AUTO)
    private Integer id;

    @TableField("userId")
    private Integer userId;

    @TableField(value = "basic", typeHandler = JacksonTypeHandler.class)
    private Map<String, Object> basic;

    @TableField(value = "educations", typeHandler = JacksonTypeHandler.class)
    private List<Map<String, Object>> educations;

    private String skills;

    /** 乐观锁版本号，每次保存自增 */
    private Integer version;

    @TableField(value = "createdAt", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;

    @TableField(value = "updatedAt", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}