package com.orange.resume.security;

/**
 * 登录用户上下文，作为 Spring Security 的 principal
 */
public record LoginUser(Integer userId, String username, String jti) {
}
