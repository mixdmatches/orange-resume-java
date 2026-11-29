package com.orange.resume.controller;

import com.orange.resume.annotation.RateLimit;
import com.orange.resume.common.result.Result;
import com.orange.resume.pojo.dto.LoginDTO;
import com.orange.resume.pojo.dto.RefreshTokenDTO;
import com.orange.resume.pojo.dto.RegisterDTO;
import com.orange.resume.pojo.dto.ResetPasswordDTO;
import com.orange.resume.pojo.dto.SendCodeDTO;
import com.orange.resume.pojo.vo.LoginVO;
import com.orange.resume.pojo.vo.RegisterVO;
import com.orange.resume.pojo.vo.UserInfoVO;
import com.orange.resume.security.LoginUser;
import com.orange.resume.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 认证相关接口，保持与 Node 版本相同的路径与返回结构
 */
@Tag(name = "认证 Auth")
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "发送注册验证码")
    @RateLimit(limit = 3, ttlSeconds = 60)
    @PostMapping("/register-code")
    public Result<Void> sendRegisterCode(@Valid @RequestBody SendCodeDTO dto) {
        authService.sendRegisterCode(dto.email());
        return Result.success();
    }

    @Operation(summary = "注册")
    @PostMapping("/register")
    public RegisterVO register(@Valid @RequestBody RegisterDTO dto) {
        return authService.register(dto);
    }

    @Operation(summary = "登录")
    @PostMapping("/login")
    public LoginVO login(@Valid @RequestBody LoginDTO dto) {
        return authService.login(dto);
    }

    @Operation(summary = "刷新 Token")
    @PostMapping("/refresh")
    public LoginVO refresh(@Valid @RequestBody RefreshTokenDTO dto) {
        return authService.refresh(dto.refreshToken());
    }

    @Operation(summary = "退出登录")
    @PostMapping("/logout")
    public Map<String, Boolean> logout(@AuthenticationPrincipal LoginUser loginUser) {
        authService.logout(loginUser.userId(), loginUser.jti());
        return Map.of("success", true);
    }

    @Operation(summary = "获取当前用户资料")
    @GetMapping("/profile")
    public UserInfoVO profile(@AuthenticationPrincipal LoginUser loginUser) {
        return authService.getProfile(loginUser.userId());
    }

    @Operation(summary = "发送重置密码验证码")
    @RateLimit(limit = 3, ttlSeconds = 60)
    @PostMapping("/forget")
    public Result<Void> forgetPassword(@Valid @RequestBody SendCodeDTO dto) {
        authService.sendResetCode(dto.email());
        return Result.success();
    }

    @Operation(summary = "重置密码")
    @RateLimit(limit = 5, ttlSeconds = 60)
    @PostMapping("/reset")
    public Result<Void> resetPassword(@Valid @RequestBody ResetPasswordDTO dto) {
        authService.resetPassword(dto.email(), dto.code(), dto.newPassword());
        return Result.success();
    }
}
