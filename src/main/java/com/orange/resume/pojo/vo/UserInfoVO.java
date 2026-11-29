package com.orange.resume.pojo.vo;

/**
 * 用户公开资料，不含密码等敏感字段
 */
public record UserInfoVO(
        Integer id,
        String username,
        String email,
        String nickname,
        String avatar
) {
}
