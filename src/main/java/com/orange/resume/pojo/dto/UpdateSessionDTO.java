package com.orange.resume.pojo.dto;

/**
 * 更新 AI 会话请求（重命名 / 归档恢复）
 */
public record UpdateSessionDTO(
        String title,
        String status
) {
}
