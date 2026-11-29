package com.orange.resume.pojo.dto;

/**
 * 更新选中服务商与润色提示词请求
 */
public record SelModelAndPromptDTO(
        String selectedProviderId,
        String polishPrompt
) {
}
