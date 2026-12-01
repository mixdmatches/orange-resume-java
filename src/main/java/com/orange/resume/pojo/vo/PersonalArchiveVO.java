package com.orange.resume.pojo.vo;

import com.orange.resume.pojo.dto.PersonalArchiveBasicDTO;
import com.orange.resume.pojo.dto.PersonalArchiveEducationDTO;

import java.time.Instant;
import java.util.List;

/**
 * 个人档案返回结构（GET / PUT 响应的 data 部分）
 * createdAt / updatedAt 为 ISO 时间字符串（UTC），尚未创建时为 null
 */
public record PersonalArchiveVO(
        PersonalArchiveBasicDTO basic,
        List<PersonalArchiveEducationDTO> educations,
        String skills,
        Integer version,
        Instant createdAt,
        Instant updatedAt
) {
}