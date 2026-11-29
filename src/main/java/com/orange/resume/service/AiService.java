package com.orange.resume.service;

import com.orange.resume.pojo.dto.GrammarCheckRequest;
import com.orange.resume.pojo.dto.JobMatchRequest;
import com.orange.resume.pojo.dto.PdfToJsonRequest;
import com.orange.resume.pojo.dto.ResumeScoreRequest;
import com.orange.resume.pojo.dto.SelfIntroRequest;
import com.orange.resume.pojo.dto.TestConnectionRequest;
import com.orange.resume.pojo.vo.GrammarCheckResultVO;
import com.orange.resume.pojo.vo.JobMatchResultVO;
import com.orange.resume.pojo.vo.ResumeScoreResultVO;
import com.orange.resume.pojo.vo.SelfIntroResultVO;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

/**
 * AI 代理业务接口：连接测试、语法纠错、简历评分、岗位匹配、自我介绍、PDF 解析
 */
public interface AiService {

    /** 测试指定服务商的 API 连接是否可用 */
    Map<String, Boolean> testConnection(Integer userId, TestConnectionRequest dto);

    /** 语法纠错（错别字、语病、标点） */
    GrammarCheckResultVO checkGrammar(Integer userId, GrammarCheckRequest dto);

    /** 简历质量深度评分（6 维度 + 等级 + 建议） */
    ResumeScoreResultVO scoreResume(Integer userId, ResumeScoreRequest dto);

    /** 简历与 JD 匹配度分析 */
    JobMatchResultVO analyzeJobMatch(Integer userId, JobMatchRequest dto);

    /** 一键生成自我介绍 */
    SelfIntroResultVO selfIntro(Integer userId, SelfIntroRequest dto);

    /** 流式将 PDF 文本解析为简历 JSON */
    SseEmitter pdfToJsonStream(Integer userId, PdfToJsonRequest dto);
}
