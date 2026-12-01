package com.orange.resume.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orange.resume.common.exception.BizException;
import com.orange.resume.common.result.ErrorCode;
import com.orange.resume.common.result.PageResult;
import com.orange.resume.mapper.ResumeMapper;
import com.orange.resume.pojo.dto.CreateResumeDTO;
import com.orange.resume.pojo.dto.UpdateResumeDTO;
import com.orange.resume.pojo.entity.Resume;
import com.orange.resume.pojo.vo.ResumeDuplicateVO;
import com.orange.resume.pojo.vo.ResumeIdVO;
import com.orange.resume.pojo.vo.ResumeSummaryVO;
import com.orange.resume.pojo.vo.ResumeUpdateResultVO;
import com.orange.resume.security.LoginUser;
import com.orange.resume.service.ResumeService;
import com.orange.resume.utils.TimeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 简历业务实现，所有权校验与 Node 版本保持一致
 */
@Service
@RequiredArgsConstructor
public class ResumeServiceImpl implements ResumeService {

    private final ResumeMapper resumeMapper;
    private final ObjectMapper objectMapper;

    @Override
    public ResumeIdVO create(CreateResumeDTO dto) {
        Resume resume = new Resume();
        resume.setId(dto.id() != null && !dto.id().isBlank() ? dto.id() : UUID.randomUUID().toString().substring(0, 8));
        resume.setUserId(LoginUser.current().userId());
        resume.setTemplateId(dto.templateId());
        resume.setTitle(dto.title());
        resume.setContent(dto.content());
        resumeMapper.insert(resume);
        return new ResumeIdVO(resume.getId());
    }

    @Override
    public PageResult<ResumeSummaryVO> list() {
        Integer userId = LoginUser.current().userId();
        List<Resume> rows = resumeMapper.selectList(Wrappers.<Resume>lambdaQuery()
                .eq(Resume::getUserId, userId)
                .orderByDesc(Resume::getUpdatedAt));
        List<ResumeSummaryVO> list = rows.stream()
                .map(r -> new ResumeSummaryVO(
                        r.getId(), r.getTitle(), r.getTemplateId(),
                        TimeUtil.toEpochMilli(r.getCreatedAt()),
                        TimeUtil.toEpochMilli(r.getUpdatedAt())))
                .toList();
        long total = resumeMapper.selectCount(Wrappers.<Resume>lambdaQuery()
                .eq(Resume::getUserId, userId));
        return new PageResult<>(list, total);
    }

    @Override
    public Map<String, Object> detail(String resumeId) {
        Resume resume = getResumeWithOwnerCheck(resumeId);
        // content 平铺后覆盖元字段，与 Node spread 行为一致
        Map<String, Object> merged = new LinkedHashMap<>();
        if (resume.getContent() != null) {
            merged.putAll(resume.getContent());
        }
        merged.put("id", resume.getId());
        merged.put("title", resume.getTitle());
        merged.put("templateId", resume.getTemplateId());
        merged.put("createdAt", TimeUtil.toEpochMilli(resume.getCreatedAt()));
        merged.put("updatedAt", TimeUtil.toEpochMilli(resume.getUpdatedAt()));
        return merged;
    }

    @Override
    public ResumeUpdateResultVO update(String resumeId, UpdateResumeDTO dto) {
        getResumeWithOwnerCheck(resumeId);

        Resume update = new Resume();
        update.setId(resumeId);
        if (dto.title() != null) {
            update.setTitle(dto.title());
        }
        if (dto.templateId() != null) {
            update.setTemplateId(dto.templateId());
        }
        update.setContent(dto.content());
        resumeMapper.updateById(update);

        Resume fresh = resumeMapper.selectById(resumeId);
        return new ResumeUpdateResultVO(resumeId, TimeUtil.toEpochMilli(fresh.getUpdatedAt()));
    }

    @Override
    public void delete(String resumeId) {
        getResumeWithOwnerCheck(resumeId);
        resumeMapper.deleteById(resumeId);
    }

    @Override
    public void deleteBatch(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "要删除的简历 ID 列表不能为空");
        }
        Integer userId = LoginUser.current().userId();
        resumeMapper.delete(Wrappers.<Resume>lambdaQuery()
                .eq(Resume::getUserId, userId)
                .in(Resume::getId, ids));
    }

    @Override
    public ResumeDuplicateVO duplicate(String resumeId) {
        Resume source = getResumeWithOwnerCheck(resumeId);

        Resume copy = new Resume();
        copy.setId(UUID.randomUUID().toString().substring(0, 8));
        copy.setUserId(LoginUser.current().userId());
        copy.setTemplateId(source.getTemplateId());
        copy.setTitle(source.getTitle() + " 副本");
        copy.setContent(deepCopy(source.getContent()));
        resumeMapper.insert(copy);
        return new ResumeDuplicateVO(copy.getId());
    }

    /**
     * 按 ID 读取并校验归属，不存在抛 40401，越权抛 40301
     */
    private Resume getResumeWithOwnerCheck(String resumeId) {
        Resume resume = resumeMapper.selectById(resumeId);
        if (resume == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "简历不存在");
        }
        if (!resume.getUserId().equals(LoginUser.current().userId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权限操作该简历");
        }
        return resume;
    }

    /**
     * 深拷贝 content，避免复制后与原记录共享嵌套引用
     */
    private Map<String, Object> deepCopy(Map<String, Object> content) {
        if (content == null) {
            return null;
        }
        return objectMapper.convertValue(content, new TypeReference<>() {
        });
    }
}
