package com.orange.resume.controller;

import com.orange.resume.annotation.RateLimit;
import com.orange.resume.common.result.Result;
import com.orange.resume.pojo.dto.LoginDTO;
import com.orange.resume.pojo.dto.RegisterDTO;
import com.orange.resume.pojo.dto.ResetPasswordDTO;
import com.orange.resume.pojo.vo.LoginVO;
import com.orange.resume.pojo.vo.RegisterVO;
import com.orange.resume.pojo.vo.UserInfoVO;
import com.orange.resume.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证相关接口，保持与 Node 版本相同的路径与返回结构
 */
@Tag(name = "认证 Auth")
@Validated
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "发送注册验证码")
    @RateLimit(limit = 3, ttlSeconds = 60)
    @PostMapping("/register-code")
    public Result<Void> sendRegisterCode(@NotBlank(message = "邮箱不能为空") @Email(message = "邮箱格式错误")
                                         @RequestBody String email) {
        authService.sendRegisterCode(email);
        return Result.success();
    }

    @Operation(summary = "注册")
    @PostMapping("/register")
    public Result<RegisterVO> register(@Valid @RequestBody RegisterDTO dto) {
        return Result.success(authService.register(dto));
    }

    @Operation(summary = "登录")
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginDTO dto) {
        return Result.success(authService.login(dto));
    }

    @Operation(summary = "刷新 Token")
    @PostMapping("/refresh")
    public Result<LoginVO> refresh(@NotBlank(message = "refreshToken 不能为空") @RequestBody String refreshToken) {
        return Result.success(authService.refresh(refreshToken));
    }

    @Operation(summary = "退出登录")
    @PostMapping("/logout")
    public Result<Void> logout() {
        authService.logout();
        return Result.success();
    }

    @Operation(summary = "获取当前用户资料")
    @GetMapping("/profile")
    public Result<UserInfoVO> profile() {
        return Result.success(authService.getProfile());
    }

    @Operation(summary = "发送重置密码验证码")
    @RateLimit(limit = 3, ttlSeconds = 60)
    @PostMapping("/forget")
    public Result<Void> forgetPassword(@NotBlank(message = "邮箱不能为空") @Email(message = "邮箱格式错误")
                                       @RequestBody String email) {
        authService.sendResetCode(email);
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