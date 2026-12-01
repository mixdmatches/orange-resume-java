package com.orange.resume.service;

import com.orange.resume.pojo.dto.SavePersonalArchiveDTO;
import com.orange.resume.pojo.vo.PersonalArchiveVO;

/**
 * 个人档案业务接口
 */
public interface PersonalArchiveService {

    /** 获取当前用户的档案，未创建时返回空档案 */
    PersonalArchiveVO get(Integer userId);

    /** 全量创建或更新档案（version 乐观锁检测并发修改） */
    PersonalArchiveVO save(Integer userId, SavePersonalArchiveDTO dto);
}