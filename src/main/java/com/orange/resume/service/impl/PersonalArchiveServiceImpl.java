package com.orange.resume.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orange.resume.common.exception.BizException;
import com.orange.resume.common.result.ErrorCode;
import com.orange.resume.mapper.PersonalArchiveMapper;
import com.orange.resume.pojo.dto.PersonalArchiveBasicDTO;
import com.orange.resume.pojo.dto.PersonalArchiveEducationDTO;
import com.orange.resume.pojo.dto.SavePersonalArchiveDTO;
import com.orange.resume.pojo.entity.PersonalArchive;
import com.orange.resume.pojo.vo.PersonalArchiveVO;
import com.orange.resume.security.LoginUser;
import com.orange.resume.service.PersonalArchiveService;
import com.orange.resume.utils.TimeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 个人档案业务实现：每个用户唯一一份，version 做乐观锁
 */
@Service
@RequiredArgsConstructor
public class PersonalArchiveServiceImpl implements PersonalArchiveService {

    private final PersonalArchiveMapper archiveMapper;
    private final ObjectMapper objectMapper;

    @Override
    public PersonalArchiveVO get() {
        PersonalArchive entity = findCurrentUserArchive();
        if (entity == null) {
            return emptyVO();
        }
        return toVO(entity);
    }

    @Override
    public PersonalArchiveVO save(SavePersonalArchiveDTO dto) {
        validateEducationIds(dto);

        PersonalArchive current = findCurrentUserArchive();

        if (current == null) {
            // 首次保存：客户端版本号必须为 0
            if (!Objects.equals(dto.version(), 0)) {
                throw conflict();
            }
            PersonalArchive entity = new PersonalArchive();
            entity.setUserId(LoginUser.current().userId());
            applyPayload(entity, dto);
            entity.setVersion(1);
            archiveMapper.insert(entity);
            return toVO(entity);
        }

        // 已存在：乐观锁校验，版本不一致说明其他标签页/设备已修改
        if (!Objects.equals(current.getVersion(), dto.version())) {
            throw conflict();
        }

        PersonalArchive update = new PersonalArchive();
        update.setId(current.getId());
        applyPayload(update, dto);
        update.setVersion(current.getVersion() + 1);
        archiveMapper.updateById(update);

        return toVO(archiveMapper.selectById(current.getId()));
    }

    private PersonalArchive findCurrentUserArchive() {
        return archiveMapper.selectOne(Wrappers.<PersonalArchive>lambdaQuery()
                .eq(PersonalArchive::getUserId, LoginUser.current().userId())
                .last("LIMIT 1"));
    }

    /** DTO（强类型）→ 实体（JSON 列存 Map/List） */
    private void applyPayload(PersonalArchive entity, SavePersonalArchiveDTO dto) {
        entity.setBasic(objectMapper.convertValue(dto.basic(),
                new TypeReference<Map<String, Object>>() {
                }));
        entity.setEducations(objectMapper.convertValue(dto.educations(),
                new TypeReference<List<Map<String, Object>>>() {
                }));
        entity.setSkills(dto.skills() == null ? "" : dto.skills());
    }

    /** 实体 → VO，时间转 ISO 字符串（UTC） */
    private PersonalArchiveVO toVO(PersonalArchive entity) {
        return new PersonalArchiveVO(
                objectMapper.convertValue(entity.getBasic(), PersonalArchiveBasicDTO.class),
                objectMapper.convertValue(entity.getEducations(),
                        new TypeReference<List<PersonalArchiveEducationDTO>>() {
                        }),
                entity.getSkills(),
                entity.getVersion(),
                TimeUtil.toInstant(entity.getCreatedAt()),
                TimeUtil.toInstant(entity.getUpdatedAt())
        );
    }

    private PersonalArchiveVO emptyVO() {
        return new PersonalArchiveVO(
                new PersonalArchiveBasicDTO("", "", "", "", ""),
                List.of(),
                "",
                0,
                null,
                null
        );
    }

    /** 同一档案内教育经历 id 不得重复（空 id 跳过） */
    private void validateEducationIds(SavePersonalArchiveDTO dto) {
        if (dto.educations() == null || dto.educations().isEmpty()) {
            return;
        }
        Set<String> ids = new HashSet<>();
        for (PersonalArchiveEducationDTO edu : dto.educations()) {
            if (edu.id() != null && !edu.id().isBlank() && !ids.add(edu.id())) {
                throw new BizException(ErrorCode.BAD_REQUEST, "教育经历 id 重复");
            }
        }
    }

    private BizException conflict() {
        return new BizException(ErrorCode.CONFLICT, "个人档案已更新，请重新加载后再保存");
    }
}