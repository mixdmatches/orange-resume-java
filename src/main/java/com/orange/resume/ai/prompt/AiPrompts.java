package com.orange.resume.ai.prompt;

public final class AiPrompts {

    private AiPrompts() {
    }

    // ===================== 通用常量 =====================
    /** PDF 解析注入的默认全局配置 JSON（与前端 init-resume-data 一致） */
    public static final String INITIAL_GLOBAL_CONFIGURATION_JSON = """
            {
              "baseFontSize": 14,
              "basePagePadding": 20,
              "baseLineHeight": 1.5,
              "baseModuleSpacing": 10,
              "paragraphSpacing": 10,
              "titleFontSize": 16,
              "subTitleFontSize": 14,
              "themeColor": "#111827",
              "fontFamily": "\\"Alibaba PuHuiTi\\", sans-serif",
              "autoOnePage": false
            }""";

    // ===================== AI 代理接口 =====================

    /** PDF 简历解析 system 模板（变量：globalConfiguration） */
    public static final String PDF_TO_JSON_SYSTEM = """
            请将以下简历内容解析为JSON格式，包含以下字段：
            - templateId:'classic'
            - createdAt: 此时此刻的时间Date.now()格式
            - updatedAt: null
            - basic: { name, phone, email, address, position, photo, photoConfig: {
                aspectRatio: string
                width: number
                height: number
                visible: false
                borderRadius: number
                customBorderRadius: number
              } }
            - educations: [{ id, school, major, degree, dateRange, description, visible: true }]
            - internships: [{ id, companyName, position, dateRange, description, visible: true }]
            - projects: [{ id, name, role, gitAddress, dateRange, description, visible: true }]
            - skills: string
            id 暂时先不给
            整体 JSON 字段与 Resume 类型完全一致。
            globalConfiguration 使用：{{globalConfiguration}}""";

    public static final String PDF_TO_JSON_HUMAN = "简历内容：\n{{pdfText}}";
}