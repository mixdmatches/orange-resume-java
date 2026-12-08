package com.orange.resume.common.constant;

/**
 * 简历相关的默认配置常量。
 */
public final class ResumeDefaults {

    private ResumeDefaults() {
    }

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
}
