package com.orange.resume.pojo.vo;

/**
 * 注册成功返回结构
 */
public record RegisterVO(
        Integer userId,
        String username,
        String email
) {
}
