package com.orange.resume.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.orange.resume.common.constant.RedisKeys;
import com.orange.resume.common.exception.BizException;
import com.orange.resume.common.result.ErrorCode;
import com.orange.resume.mapper.UserMapper;
import com.orange.resume.pojo.dto.ChangePasswordDTO;
import com.orange.resume.pojo.entity.User;
import com.orange.resume.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 用户业务实现，BCrypt 哈希与 Node bcryptjs 互通
 */
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final StringRedisTemplate redisTemplate;

    @Override
    public User createUser(String username, String email, String password) {
        User exist = userMapper.selectOne(Wrappers.<User>lambdaQuery()
                .and(w -> w.eq(User::getUsername, username).or().eq(User::getEmail, email))
                .last("LIMIT 1"));
        if (exist != null) {
            if (username.equals(exist.getUsername())) {
                throw new BizException(ErrorCode.USER_ALREADY_EXISTS, "用户名已存在");
            }
            throw new BizException(ErrorCode.USER_ALREADY_EXISTS, "邮箱已注册");
        }

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(password));
        userMapper.insert(user);
        return user;
    }

    @Override
    public User findByUsernameOrEmail(String identifier) {
        return userMapper.selectOne(Wrappers.<User>lambdaQuery()
                .and(w -> w.eq(User::getUsername, identifier).or().eq(User::getEmail, identifier))
                .last("LIMIT 1"));
    }

    @Override
    public User findByEmail(String email) {
        return userMapper.selectOne(Wrappers.<User>lambdaQuery()
                .eq(User::getEmail, email)
                .last("LIMIT 1"));
    }

    @Override
    public User findById(Integer id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        return user;
    }

    @Override
    public void updatePassword(Integer userId, String newPassword) {
        User update = new User();
        update.setId(userId);
        update.setPasswordHash(passwordEncoder.encode(newPassword));
        userMapper.updateById(update);
    }

    @Override
    public void deleteAccount(Integer userId) {
        userMapper.deleteById(userId);
        revokeAllTokens(userId);
    }

    @Override
    public void changePassword(Integer userId, ChangePasswordDTO dto) {
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        if (!passwordEncoder.matches(dto.oldPassword(), user.getPasswordHash())) {
            throw new BizException(ErrorCode.USER_ALREADY_EXISTS, "旧密码错误");
        }
        updatePassword(userId, dto.newPassword());
        // 改密后踢掉所有设备
        revokeAllTokens(userId);
    }

    /**
     * 扫描并删除 rt:{userId}:* 全部白名单
     */
    private void revokeAllTokens(Integer userId) {
        String pattern = String.format(RedisKeys.REFRESH_TOKEN_PATTERN, userId);
        List<String> keys = new ArrayList<>();
        try (Cursor<String> cursor = redisTemplate.scan(
                ScanOptions.scanOptions().match(pattern).count(100).build())) {
            cursor.forEachRemaining(keys::add);
        }
        if (!keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }
}