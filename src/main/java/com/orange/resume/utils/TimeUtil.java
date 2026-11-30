package com.orange.resume.utils;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * 时间工具：数据库存 UTC 字面值，转 epoch 毫秒必须用 UTC 时区，与 Node Date.getTime() 保持一致
 */
public final class TimeUtil {

    private TimeUtil() {
    }

    /**
     * LocalDateTime（UTC 字面值）转毫秒时间戳，null 返回 null
     */
    public static Long toEpochMilli(LocalDateTime dt) {
        return dt == null ? null : dt.toInstant(ZoneOffset.UTC).toEpochMilli();
    }

    /**
     * LocalDateTime（UTC 字面值）转 Instant，用于 ISO 字符串序列化，null 返回 null
     */
    public static Instant toInstant(LocalDateTime dt) {
        return dt == null ? null : dt.toInstant(ZoneOffset.UTC);
    }

    /**
     * 毫秒时间戳转 LocalDateTime（UTC 字面值），null 返回 null
     */
    public static LocalDateTime fromEpochMilli(Long epochMilli) {
        return epochMilli == null ? null : LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMilli), ZoneOffset.UTC);
    }

    /**
     * 当前 UTC 时间，用于写入数据库
     */
    public static LocalDateTime nowUtc() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }
}