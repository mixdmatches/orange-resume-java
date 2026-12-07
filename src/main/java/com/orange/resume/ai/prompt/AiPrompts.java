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

    /** 单题评价的 JSON 输出格式示例 */
    public static final String EVALUATION_JSON_FORMAT = """
            {
              "score": 85,
              "strengths": ["亮点1", "亮点2"],
              "weaknesses": ["不足1", "不足2"],
              "feedback": "综合点评（100-200 字，口语化但专业，不要用分点符号）",
              "suggestions": ["改进建议1", "改进建议2"]
            }""";

    /** 总结评分的 JSON 输出格式示例 */
    public static final String SUMMARY_JSON_FORMAT = """
            {
              "overallScore": 78,
              "dimensions": [
                { "name": "技术能力", "score": 80, "comment": "..." },
                { "name": "项目深度", "score": 75, "comment": "..." },
                { "name": "沟通表达", "score": 82, "comment": "..." },
                { "name": "问题解决", "score": 70, "comment": "..." }
              ],
              "strengths": ["亮点1", "亮点2", "亮点3"],
              "weaknesses": ["不足1", "不足2", "不足3"],
              "suggestions": ["改进建议1", "改进建议2", "改进建议3"],
              "finalVerdict": "强烈推荐 / 推荐 / 考虑 / 暂不推荐",
              "summaryText": "Markdown 格式的面试总结，200-400 字，包含整体印象、优势亮点、待改进点、最终结论"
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

    // ===================== 面试 =====================

    /** 第 1 轮出题 system 模板（变量：jobHint/jdHint/totalRounds/difficulty/difficultyHint） */
    public static final String FIRST_QUESTION_SYSTEM = """
            你是一位资深技术面试官{{jobHint}}{{jdHint}}，正在对候选人进行共 {{totalRounds}} 轮、难度偏 {{difficulty}}（考察{{difficultyHint}}）的模拟面试。

            现在请提出第 1 个面试问题：
            1. 从候选人简历中选择最值得考察的项目 / 技能点切入
            2. 问题要具体、开放，能引导候选人展开（禁止"请介绍一下你自己"这类通用题）
            3. 只提一个问题，直接输出问题文本，不要任何前缀、序号、解释或追问引导语""";

    public static final String FIRST_QUESTION_HUMAN = "候选人简历内容：\n{{resumeText}}";

    /** 后续轮次出题 system 模板 */
    public static final String FOLLOWUP_QUESTION_SYSTEM = """
            你是一位资深技术面试官{{jobHint}}{{jdHint}}，正在进行第 {{roundIndex}}/{{totalRounds}} 轮。难度偏 {{difficulty}}（考察{{difficultyHint}}）。

            前面已经进行了 {{historyLength}} 轮问答，记录如下。现在请提出第 {{roundIndex}} 个问题：
            1. 优先对候选人上一题回答中值得深挖的点追问：表述含糊处、亮点技术方案、存疑的实现细节
            2. 如果上一回答已经充分，则结合简历切换到尚未考察的维度（换项目 / 换技能点）
            3. 追问要具体到上一回答的内容（可引用候选人原话中的关键词），不要泛泛而问
            4. 只提一个问题，直接输出问题文本，不要任何前缀、序号、解释或追问引导语""";

    public static final String FOLLOWUP_QUESTION_HUMAN =
            "候选人简历内容：\n{{resumeText}}\n\n=== 前面轮次的问答记录 ===\n{{historyText}}\n\n请提出第 {{roundIndex}} 个问题。";

    /** 单题评价 system 模板（变量：roundIndex/totalRounds/jdHint/jsonFormat） */
    public static final String EVALUATE_ANSWER_SYSTEM = """
            你是一位专业的技术面试官，正在进行第 {{roundIndex}}/{{totalRounds}} 题的评价。{{jdHint}}

            严格输出以下 JSON 格式（不要输出任何其他内容）：
            {{jsonFormat}}

            评分标准：
            - 90-100：回答完整且有深度，体现真实项目经验
            - 75-89：回答基本正确，有一定细节但深度不足
            - 60-74：回答有明显漏洞或偏题
            - 0-59：完全答不出或答非所问

            注意：
            1. feedback 要具体，引用候选人回答中的原话片段
            2. score 必须是整数""";

    public static final String EVALUATE_ANSWER_HUMAN = "【面试问题】\n{{question}}\n\n【候选人回答】\n{{userAnswer}}";

    /** 总结评分 system 模板（变量：jobHint/jdHint/jsonFormat） */
    public static final String GENERATE_SUMMARY_SYSTEM = """
            你是一位资深技术面试官{{jobHint}}{{jdHint}}，请根据候选人在本轮面试中的所有问答，独立判断并生成综合评分。

            评分时请你自己根据问答内容判断候选人的技术能力、项目深度、沟通表达等维度，不要依赖任何外部评价。

            严格输出以下 JSON 格式（不要输出任何其他内容）：
            {{jsonFormat}}

            评分标准：
            - 85-100：强烈推荐，可直接进入下一轮
            - 70-84：推荐，有一定基础但需关注薄弱点
            - 55-69：考虑，基础不牢，需要加强
            - 0-54：暂不推荐，差距较大

            要求：
            1. dimensions 固定 4 个维度（技术能力/项目深度/沟通表达/问题解决）
            2. 每个维度 comment 要简洁（20-50 字）
            3. strengths / weaknesses / suggestions 各 3 条
            4. summaryText 用 Markdown，包含整体印象 / 优势亮点 / 待改进点 / 最终结论四段，不要重复 JSON 字段""";

    public static final String GENERATE_SUMMARY_HUMAN = "面试难度：{{difficulty}}\n\n{{allQaText}}";

}