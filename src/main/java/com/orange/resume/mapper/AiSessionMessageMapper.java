package com.orange.resume.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.orange.resume.pojo.entity.AiSessionMessage;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * AI 会话消息 Mapper
 */
public interface AiSessionMessageMapper extends BaseMapper<AiSessionMessage> {

    /**
     * 批量统计一批会话各自的消息数（避免列表场景的 N+1 查询）。
     */
    List<Map<String, Object>> countBySessionIds(@Param("sessionIds") List<Long> sessionIds);
}
