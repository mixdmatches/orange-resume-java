package com.orange.resume.pojo.dto;

import jakarta.validation.constraints.Size;

/**
 * 档案基本信息（姓名、求职意向、联系方式），复用简历 Basic 的联系信息子集
 */
public record PersonalArchiveBasicDTO(

        @Size(max = 50, message = "姓名长度不能超过 50 字符")
        String name,

        @Size(max = 50, message = "求职意向长度不能超过 50 字符")
        String position,

        @Size(max = 30, message = "联系电话长度不能超过 30 字符")
        String phone,

        @Size(max = 100, message = "邮箱长度不能超过 100 字符")
        String email,

        @Size(max = 100, message = "地址长度不能超过 100 字符")
        String address
) {
}