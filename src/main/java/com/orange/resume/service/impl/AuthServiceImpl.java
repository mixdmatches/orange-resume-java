package com.orange.resume.service.impl;

import com.orange.resume.common.constant.RedisKeys;
import com.orange.resume.common.exception.BizException;
import com.orange.resume.common.result.ErrorCode;
import com.orange.resume.config.JwtProperties;
import com.orange.resume.config.OtpProperties;
import com.orange.resume.pojo.dto.LoginDTO;
import com.orange.resume.pojo.dto.RegisterDTO;
import com.orange.resume.pojo.entity.User;
import com.orange.resume.pojo.vo.LoginVO;
import com.orange.resume.pojo.vo.RegisterVO;
import com.orange.resume.pojo.vo.UserInfoVO;
import com.orange.resume.security.JwtTokenProvider;
import com.orange.resume.security.LoginUser;
import com.orange.resume.service.AuthService;
import com.orange.resume.service.UserService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final String PREFIX_REGISTER = "reg";
    private static final String PREFIX_RESET = "pwd";
    private static final String INVALID_REFRESH_MESSAGE = "登录状态已失效，请重新登录";

    private final UserService userService;
    private final StringRedisTemplate redisTemplate;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final JwtProperties jwtProperties;
    private final OtpProperties otpProperties;
    private final JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String mailFrom;

    @Override
    public RegisterVO register(RegisterDTO dto) {
        verifyCode(dto.email(), dto.code(), PREFIX_REGISTER);
        User user = userService.createUser(dto.username(), dto.email(), dto.password());
        return new RegisterVO(user.getId(), user.getUsername(), user.getEmail());
    }

    @Override
    public LoginVO login(LoginDTO dto) {
        User user = userService.findByUsernameOrEmail(dto.usernameOrEmail());
        if (user == null || !passwordEncoder.matches(dto.password(), user.getPasswordHash())) {
            throw new BizException(ErrorCode.INVALID_CREDENTIALS, "用户不存在或密码错误");
        }
        return issueTokens(user);
    }

    @Override
    public LoginVO refresh(String refreshToken) {
        Claims claims = parseRefreshToken(refreshToken);
        Number userIdClaim = claims.get("userId", Number.class);
        String jti = claims.get("jti", String.class);
        if (userIdClaim == null || jti == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, INVALID_REFRESH_MESSAGE);
        }
        Integer userId = userIdClaim.intValue();
        String key = String.format(RedisKeys.REFRESH_TOKEN, userId, jti);
        if (!Boolean.TRUE.equals(redisTemplate.hasKey(key))) {
            throw new BizException(ErrorCode.UNAUTHORIZED, INVALID_REFRESH_MESSAGE);
        }
        // 轮换：旧 refreshToken 使用一次后立即作废
        redisTemplate.delete(key);
        return issueTokens(userService.findById(userId));
    }

    @Override
    public void logout() {
        LoginUser loginUser = LoginUser.current();
        if (loginUser.userId() != null && loginUser.jti() != null) {
            redisTemplate.delete(String.format(RedisKeys.REFRESH_TOKEN, loginUser.userId(), loginUser.jti()));
        }
    }

    @Override
    public void sendRegisterCode(String email) {
        if (userService.findByEmail(email) != null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "邮箱已注册");
        }
        sendCode(email, PREFIX_REGISTER, "橙子简历 - 注册验证码");
    }

    @Override
    public void sendResetCode(String email) {
        if (userService.findByEmail(email) == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "邮箱未注册");
        }
        sendCode(email, PREFIX_RESET, "橙子简历 - 密码重置验证码");
    }

    @Override
    public void resetPassword(String email, String code, String newPassword) {
        verifyCode(email, code, PREFIX_RESET);
        User user = userService.findByEmail(email);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        userService.updatePassword(user, newPassword);
    }

    @Override
    public UserInfoVO getProfile() {
        return toUserInfo(userService.findById(LoginUser.current().userId()));
    }

    /**
     * 签发 accessToken + refreshToken，并把 jti 写入 Redis 白名单
     */
    private LoginVO issueTokens(User user) {
        String jti = UUID.randomUUID().toString();
        String accessToken = jwtTokenProvider.createToken(
                user.getId(), user.getUsername(), jti,
                JwtTokenProvider.TYPE_ACCESS, jwtProperties.accessExpiresSeconds());
        String refreshToken = jwtTokenProvider.createToken(
                user.getId(), user.getUsername(), jti,
                JwtTokenProvider.TYPE_REFRESH, jwtProperties.refreshExpiresSeconds());
        redisTemplate.opsForValue().set(
                String.format(RedisKeys.REFRESH_TOKEN, user.getId(), jti), "1",
                Duration.ofSeconds(jwtProperties.refreshExpiresSeconds()));
        return new LoginVO(accessToken, refreshToken, toUserInfo(user));
    }

    /**
     * 解析 refreshToken，并确认 token 类型正确
     */
    private Claims parseRefreshToken(String refreshToken) {
        try {
            Claims claims = jwtTokenProvider.parse(refreshToken);
            if (!JwtTokenProvider.TYPE_REFRESH.equals(claims.get("type", String.class))) {
                throw new BizException(ErrorCode.UNAUTHORIZED, "无效的令牌类型");
            }
            return claims;
        } catch (JwtException | IllegalArgumentException e) {
            throw new BizException(ErrorCode.UNAUTHORIZED, INVALID_REFRESH_MESSAGE);
        }
    }

    /**
     * 生成并发送 6 位验证码，写入验证码、冷却、失败计数
     */
    private void sendCode(String email, String prefix, String subject) {
        String cooldownKey = String.format(RedisKeys.COOLDOWN, prefix, email);
        if (Boolean.TRUE.equals(redisTemplate.hasKey(cooldownKey))) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请求过于频繁，请稍后再试");
        }

        String code = String.valueOf(ThreadLocalRandom.current().nextInt(100000, 1000000));
        String codeHash = hmacSha256Hex(code, otpProperties.hmacSecret());
        redisTemplate.opsForValue().set(String.format(RedisKeys.CODE, prefix, email), codeHash,
                Duration.ofSeconds(otpProperties.codeTtlSeconds()));
        redisTemplate.opsForValue().set(cooldownKey, "1",
                Duration.ofSeconds(otpProperties.resendCooldownSeconds()));
        redisTemplate.delete(String.format(RedisKeys.ATTEMPTS, prefix, email));

        sendMail(email, subject, code);
    }

    /**
     * 校验验证码：先看失败次数，再比对 HMAC，成功后一次性删除
     */
    private void verifyCode(String email, String code, String prefix) {
        String attemptsKey = String.format(RedisKeys.ATTEMPTS, prefix, email);
        String attemptsValue = redisTemplate.opsForValue().get(attemptsKey);
        int attempts = attemptsValue == null ? 0 : Integer.parseInt(attemptsValue);
        if (attempts >= otpProperties.maxAttempts()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "验证码错误次数过多，请重新获取");
        }

        String codeKey = String.format(RedisKeys.CODE, prefix, email);
        String storedHash = redisTemplate.opsForValue().get(codeKey);
        if (storedHash == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "验证码已过期或不存在");
        }
        if (!hmacSha256Hex(code, otpProperties.hmacSecret()).equals(storedHash)) {
            Long newAttempts = redisTemplate.opsForValue().increment(attemptsKey);
            if (newAttempts != null && newAttempts == 1L) {
                redisTemplate.expire(attemptsKey, Duration.ofSeconds(otpProperties.codeTtlSeconds()));
            }
            throw new BizException(ErrorCode.BAD_REQUEST, "验证码错误");
        }
        redisTemplate.delete(List.of(codeKey, attemptsKey));
    }

    /**
     * 发送 HTML 验证码邮件
     */
    private void sendMail(String email, String subject, String code) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, StandardCharsets.UTF_8.name());
            helper.setFrom(mailFrom);
            helper.setTo(email);
            helper.setSubject(subject);
            helper.setText("<p>您的验证码是：<strong>" + code + "</strong>，5 分钟内有效。</p>", true);
            mailSender.send(message);
        } catch (MessagingException e) {
            log.error("验证码邮件发送失败, email={}", email, e);
            throw new BizException(ErrorCode.INTERNAL_ERROR, "验证码发送失败");
        }
    }

    /**
     * 实体转公开资料 VO
     */
    private UserInfoVO toUserInfo(User user) {
        return new UserInfoVO(user.getId(), user.getUsername(), user.getEmail(),
                user.getNickname(), user.getAvatar());
    }

    /** 计算 HmacSHA256 并输出小写 hex（验证码摘要，Redis 不存明文） */
    private String hmacSha256Hex(String data, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("HMAC 计算失败", e);
        }
    }
}