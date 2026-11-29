package com.orange.resume.pojo.vo;

/**
 * 选中服务商与润色提示词
 */
public record SelModelAndPromptVO(
        String selectedProviderId,
        String polishPrompt
) {
}
