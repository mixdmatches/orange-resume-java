package com.orange.resume.pojo.vo;

/**
 * 登录 / 刷新令牌统一返回结构
 */
public record LoginVO(
        String accessToken,
        String refreshToken,
        UserInfoVO userInfo
) {
}
