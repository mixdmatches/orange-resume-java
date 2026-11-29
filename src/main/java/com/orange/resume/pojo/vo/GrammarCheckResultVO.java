package com.orange.resume.pojo.vo;

import java.util.List;

/** 语法纠错结果 */
public record GrammarCheckResultVO(
        List<GrammarIssueVO> issues
) {
}
