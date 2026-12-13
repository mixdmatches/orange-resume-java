package com.orange.resume.security;

import com.orange.resume.common.constant.RedisKeys;
import com.orange.resume.mapper.UserMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.Collections;

/**
 * 解析 Bearer Token 并写入 SecurityContext；任何异常都只跳过认证，不直接拦截请求
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider tokenProvider;
    private final UserMapper userMapper;
    private final StringRedisTemplate redisTemplate;

    /** 用户存在性缓存 TTL：JWT 鉴权命中后回源 DB 时写入 */
    private static final Duration USER_EXISTS_TTL = Duration.ofMinutes(5);

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith("Bearer ")) {
            authenticate(header.substring(7));
        }
        filterChain.doFilter(request, response);
    }

    /**
     * 校验 accessToken 并写入上下文，失败则保持匿名
     */
    private void authenticate(String token) {
        try {
            Claims claims = tokenProvider.parse(token);
            if (!JwtTokenProvider.TYPE_ACCESS.equals(claims.get("type", String.class))) {
                return;
            }
            Number userIdClaim = claims.get("userId", Number.class);
            if (userIdClaim == null) {
                return;
            }
            Integer userId = userIdClaim.intValue();
            // 高频校验改为 Redis 缓存存在性，命中免 DB；未命中回源 DB 并回填缓存。
            if (!userExists(userId)) {
                return;
            }
            LoginUser loginUser = new LoginUser(
                    userId,
                    claims.get("username", String.class),
                    claims.get("jti", String.class)
            );
            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(loginUser, null, Collections.emptyList());
            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (JwtException | IllegalArgumentException ignored) {
            SecurityContextHolder.clearContext();
        }
    }

    /**
     * 校验用户是否仍存在：优先查 Redis 存在性缓存，命中直接返回；
     * 未命中回源 DB，并回填缓存（存在写 "1"、不存在写空并设短 TTL 防穿透）。
     */
    private boolean userExists(Integer userId) {
        String key = String.format(RedisKeys.USER_EXISTS, userId);
        try {
            String cached = redisTemplate.opsForValue().get(key);
            if (cached != null) {
                return cached.isEmpty() ? false : true;
            }
        } catch (Exception ignored) {
            // Redis 异常降级：直接回源 DB，不阻断鉴权
        }
        boolean exists = userMapper.selectById(userId) != null;
        try {
            redisTemplate.opsForValue().set(key, exists ? "1" : "", USER_EXISTS_TTL);
        } catch (Exception ignored) {
        }
        return exists;
    }
}
