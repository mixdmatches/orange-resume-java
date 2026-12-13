package com.orange.resume.common.constant;

public final class RedisKeys {

    private RedisKeys() {
    }

    /** refreshToken 白名单：rt:{userId}:{jti} */
    public static final String REFRESH_TOKEN = "rt:%d:%s";

    /** 某用户全部 refreshToken 的扫描模式：rt:{userId}:* */
    public static final String REFRESH_TOKEN_PATTERN = "rt:%d:*";

    /** 验证码：{prefix}:code:{email} */
    public static final String CODE = "%s:code:%s";

    /** 验证码失败次数：{prefix}:attempts:{email} */
    public static final String ATTEMPTS = "%s:attempts:%s";

    /** 发送冷却：{prefix}:cooldown:{email} */
    public static final String COOLDOWN = "%s:cooldown:%s";

    /** 用户存在性缓存：uexist:{userId}（JWT 鉴权高频校验，值为 "1"） */
    public static final String USER_EXISTS = "uexist:%d";
}