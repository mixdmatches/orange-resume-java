package com.orange.resume.ai.chat.tools;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orange.resume.mapper.AiSessionMapper;
import com.orange.resume.mapper.ResumeMapper;
import com.orange.resume.pojo.entity.AiSession;
import com.orange.resume.pojo.entity.Resume;
import com.orange.resume.utils.TimeUtil;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 对话助手的简历查询工具。通过 @Tool/@P 注解由 LangChain4j 自动生成 Schema 并反序列化参数，
 * 通过 @ToolMemoryId 注入会话标识反查当前会话（工具在独立线程执行，不依赖 ThreadLocal）。
 */
@Component
@RequiredArgsConstructor
public class ResumeTool {

    private final ResumeMapper resumeMapper;
    private final AiSessionMapper sessionMapper;
    private final ObjectMapper objectMapper;

    /** 获取当前会话绑定简历的完整结构化内容 */
    @Tool(name = "get_resume", value = """
            获取当前会话所绑定简历的最新完整内容。需要分析、评分、修改简历时调用。
            """)
    public String getResume(@ToolMemoryId String memoryId) throws Exception {
        AiSession session = sessionMapper.selectById(Long.valueOf(memoryId));
        if (session == null) {
            return "当前会话不存在或已删除";
        }
        String id = session.getResumeId();
        if (id == null || id.isBlank()) {
            return "当前会话未绑定简历，请提示用户先选择一份简历";
        }
        Resume resume = resumeMapper.selectOne(Wrappers.<Resume>lambdaQuery()
                .eq(Resume::getId, id).eq(Resume::getUserId, session.getUserId()).last("LIMIT 1"));
        if (resume == null) {
            return "未找到简历「" + id + "」";
        }
        // 使用 HashMap 而非 Map.of，避免任一字段为 null 时抛出 NPE
        Map<String, Object> result = new HashMap<>();
        result.put("id", resume.getId());
        result.put("title", resume.getTitle());
        result.put("templateId", resume.getTemplateId());
        result.put("content", resume.getContent() == null ? Map.of() : resume.getContent());
        return objectMapper.writeValueAsString(result);
    }

    /** 列出当前用户所有简历（ID、标题、更新时间），并标记会话当前绑定的那份 */
    @Tool(name = "list_resumes", value = """
            列出当前用户拥有的所有简历（ID、标题、更新时间）。当用户提到"我的简历"但未指定具体哪份时调用。
            """)
    public String listResumes(@ToolMemoryId String memoryId) throws Exception {
        AiSession session = sessionMapper.selectById(Long.valueOf(memoryId));
        if (session == null) {
            return "当前会话不存在或已删除";
        }
        List<Resume> rows = resumeMapper.selectList(Wrappers.<Resume>lambdaQuery()
                .eq(Resume::getUserId, session.getUserId()).orderByDesc(Resume::getUpdatedAt));
        List<Map<String, Object>> list = new ArrayList<>();
        for (Resume r : rows) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", r.getId());
            m.put("title", r.getTitle());
            m.put("updatedAt", TimeUtil.toInstant(r.getUpdatedAt()));
            m.put("current", r.getId().equals(session.getResumeId()));
            list.add(m);
        }
        return objectMapper.writeValueAsString(list);
    }
}