package com.orange.resume.common.result;

import lombok.Getter;

/**
 * 统一响应结构：{ code, message, data }，code=0 表示成功
 */
@Getter
public class Result<T> {

    private final int code;
    private final String message;
    private final T data;

    private Result(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    /**
     * 构造无数据的成功响应
     */
    public static <T> Result<T> success() {
        return success(null);
    }

    /**
     * 构造携带数据的成功响应
     */
    public static <T> Result<T> success(T data) {
        return new Result<>(ErrorCode.SUCCESS.getCode(), ErrorCode.SUCCESS.getMessage(), data);
    }

    /**
     * 按错误码构造失败响应
     */
    public static <T> Result<T> failure(ErrorCode errorCode) {
        return failure(errorCode.getCode(), errorCode.getMessage());
    }

    /**
     * 按错误码构造失败响应，使用自定义文案
     */
    public static <T> Result<T> failure(ErrorCode errorCode, String message) {
        return failure(errorCode.getCode(), message);
    }

    /**
     * 构造自定义错误码与文案的失败响应
     */
    public static <T> Result<T> failure(int code, String message) {
        return new Result<>(code, message, null);
    }
}
