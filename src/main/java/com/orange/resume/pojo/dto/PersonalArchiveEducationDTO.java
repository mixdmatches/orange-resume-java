package com.orange.resume.pojo.dto;

import jakarta.validation.constraints.Size;

/**
 * 档案教育经历（不含简历展示层的 visible 字段）
 * id 使用稳定 UUID，后端校验同一档案内不重复
 */
public record PersonalArchiveEducationDTO(

        String id,

        @Size(max = 100, message = "学校名称长度不能超过 100 字符")
        String school,

        @Size(max = 100, message = "专业名称长度不能超过 100 字符")
        String major,

        @Size(max = 50, message = "学历长度不能超过 50 字符")
        String degree,

        @Size(max = 50, message = "起止时间长度不能超过 50 字符")
        String dateRange,

        @Size(max = 50, message = "GPA 长度不能超过 50 字符")
        String gpa,

        @Size(max = 2000, message = "描述长度不能超过 2000 字符")
        String description
) {
}