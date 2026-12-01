package com.orange.resume.pojo.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 保存个人档案入参（PUT 全量替换，幂等 upsert）
 * 数组中删掉的教育经历会被后端删除；version 用于多标签页/多设备并发修改检测
 */
public record SavePersonalArchiveDTO(

        @NotNull(message = "基本信息不能为空")
        @Valid
        PersonalArchiveBasicDTO basic,

        @NotNull(message = "教育经历不能为空")
        @Valid
        List<PersonalArchiveEducationDTO> educations,

        @Size(max = 5000, message = "个人技能长度不能超过 5000 字符")
        String skills,

        @NotNull(message = "版本号不能为空")
        Integer version
) {
}