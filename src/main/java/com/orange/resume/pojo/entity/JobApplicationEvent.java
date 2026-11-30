package com.orange.resume.pojo.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 投递状态变更事件，对应 job_application_event 表（列名为驼峰命名）
 * 每条记录表示「某个时间点进入了某个状态」，用于时间线与阶段停留时长统计
 */
@Data
@TableName("job_application_event")
public class JobApplicationEvent {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("applicationId")
    private Long applicationId;

    @TableField("userId")
    private Integer userId;

    /** 变更前状态码，创建记录时为 null */
    @TableField("fromStatus")
    private String fromStatus;

    /** 变更后状态码 */
    @TableField("toStatus")
    private String toStatus;

    private String note;

    /** 进入 toStatus 的时间 */
    @TableField("occurredAt")
    private LocalDateTime occurredAt;

    @TableField(value = "createdAt", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
}