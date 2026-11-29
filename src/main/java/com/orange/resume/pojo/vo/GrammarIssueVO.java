package com.orange.resume.pojo.vo;

/** 单条语法问题 */
public record GrammarIssueVO(
        String section,
        String original,
        String suggestion,
        String reason,
        String severity
) {
}
