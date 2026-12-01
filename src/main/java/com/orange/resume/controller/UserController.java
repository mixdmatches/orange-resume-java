package com.orange.resume.controller;

import com.orange.resume.common.result.Result;
import com.orange.resume.pojo.dto.ChangePasswordDTO;
import com.orange.resume.pojo.dto.SavePersonalArchiveDTO;
import com.orange.resume.pojo.vo.PersonalArchiveVO;
import com.orange.resume.security.LoginUser;
import com.orange.resume.service.PersonalArchiveService;
import com.orange.resume.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户相关接口（个人档案、账号；AI 配置留到第二批）
 */
@Tag(name = "用户 User")
@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final PersonalArchiveService personalArchiveService;

    @Operation(summary = "注销账号（级联删除简历与 AI 数据）")
    @PostMapping("/delete")
    public Result<Void> deleteAccount(@AuthenticationPrincipal LoginUser loginUser) {
        userService.deleteAccount(loginUser.userId());
        return Result.success();
    }

    @Operation(summary = "修改密码（改密后所有设备下线）")
    @PostMapping("/change-password")
    public Result<Void> changePassword(@AuthenticationPrincipal LoginUser loginUser,
                                       @Valid @RequestBody ChangePasswordDTO dto) {
        userService.changePassword(loginUser.userId(), dto);
        return Result.success();
    }

    @Operation(summary = "获取当前登录用户的个人档案")
    @GetMapping("/personal-archive")
    public PersonalArchiveVO getPersonalArchive(@AuthenticationPrincipal LoginUser loginUser) {
        return personalArchiveService.get(loginUser.userId());
    }

    @Operation(summary = "全量创建或更新个人档案（幂等 upsert）")
    @PutMapping("/personal-archive")
    public PersonalArchiveVO savePersonalArchive(@AuthenticationPrincipal LoginUser loginUser,
                                                 @Valid @RequestBody SavePersonalArchiveDTO dto) {
        return personalArchiveService.save(loginUser.userId(), dto);
    }
}