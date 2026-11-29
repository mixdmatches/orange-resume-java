package com.orange.resume.service;

import com.orange.resume.pojo.dto.ChangePasswordDTO;
import com.orange.resume.pojo.entity.User;

/**
 * 用户业务接口
 */
public interface UserService {

    /** 注册建号，用户名或邮箱重复时抛出 40003 */
    User createUser(String username, String email, String password);

    /** 按用户名或邮箱查询，未找到返回 null */
    User findByUsernameOrEmail(String identifier);

    /** 按邮箱查询，未找到返回 null */
    User findByEmail(String email);

    /** 按 ID 查询，未找到抛出 40401 */
    User findById(Integer id);

    /** 重置为新的明文密码（内部做 bcrypt 哈希） */
    void updatePassword(Integer userId, String newPassword);

    /** 注销账号并清理所有 refreshToken 白名单 */
    void deleteAccount(Integer userId);

    /** 修改密码，旧密码错误返回 40003 */
    void changePassword(Integer userId, ChangePasswordDTO dto);
}
