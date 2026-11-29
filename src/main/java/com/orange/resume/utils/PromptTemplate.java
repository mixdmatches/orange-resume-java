package com.orange.resume.utils;

import java.util.Map;

/**
 * 提示词模板渲染：把模板中的 {name} 占位符替换为对应值。
 * 非 {word} 形式的字面花括号（如 JSON 示例）不受影响。
 */
public final class PromptTemplate {

    private PromptTemplate() {
    }

    /** 渲染模板，变量缺失时保留原占位符文本 */
    public static String render(String template, Map<String, ?> vars) {
        String result = template;
        for (Map.Entry<String, ?> entry : vars.entrySet()) {
            result = result.replace("{" + entry.getKey() + "}", String.valueOf(entry.getValue()));
        }
        return result;
    }
}
