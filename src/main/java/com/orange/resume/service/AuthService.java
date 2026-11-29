package com.orange.resume.service;

import com.orange.resume.pojo.dto.LoginDTO;
import com.orange.resume.pojo.dto.RegisterDTO;
import com.orange.resume.pojo.vo.LoginVO;
import com.orange.resume.pojo.vo.RegisterVO;
import com.orange.resume.pojo.vo.UserInfoVO;

/**
 * 认证业务接口
 */
public interface AuthService {

    /** 校验邮箱验证码后注册 */
    RegisterVO register(RegisterDTO dto);

    /** 用户名或邮箱 + 密码登录，签发双 Token */
    LoginVO login(LoginDTO dto);

    /** 刷新令牌，旧 refreshToken 立即失效 */
    LoginVO refresh(String refreshToken);

    /** 退出登录，删除当前 refreshToken 白名单 */
    void logout(Integer userId, String jti);

    /** 发送注册验证码 */
    void sendRegisterCode(String email);

    /** 发送重置密码验证码 */
    void sendResetCode(String email);

    /** 校验验证码并重置密码 */
    void resetPassword(String email, String code, String newPassword);

    /** 查询当前登录用户资料 */
    UserInfoVO getProfile(Integer userId);
}
