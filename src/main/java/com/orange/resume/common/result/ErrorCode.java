package com.orange.resume.common.result;

import lombok.Getter;

/**
 * 统一错误码
 */
@Getter
public enum ErrorCode {

    /** 成功 */
    SUCCESS(0, "success"),
    /** 参数校验失败 */
    BAD_REQUEST(40001, "参数校验失败"),
    /** 用户不存在或密码错误 */
    INVALID_CREDENTIALS(40002, "用户不存在或密码错误"),
    /** 用户名或邮箱已存在 */
    USER_ALREADY_EXISTS(40003, "资源已存在"),
    /** 未登录 / Token 无效 / Token 过期 */
    UNAUTHORIZED(40101, "未登录或登录已过期"),
    /** 无权限操作 */
    FORBIDDEN(40301, "无权限操作"),
    /** 资源不存在 */
    NOT_FOUND(40401, "资源不存在"),
    /** 并发冲突，数据已被其他请求修改 */
    CONFLICT(40901, "操作冲突，请刷新后重试"),
    /** 服务器内部错误 */
    INTERNAL_ERROR(50001, "服务器内部错误");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}