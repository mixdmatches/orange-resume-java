package com.orange.resume.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 登录用户上下文，作为 Spring Security 的 principal
 */
public record LoginUser(Integer userId, String username, String jti) {

    public static LoginUser current() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof LoginUser loginUser)) {
            throw new IllegalStateException("当前线程没有已认证的登录用户");
        }
        return loginUser;
    }
}
