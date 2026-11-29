package com.orange.resume.common.exception;

import com.orange.resume.common.result.ErrorCode;
import lombok.Getter;

/**
 * 业务异常，由全局异常处理器转换为统一响应
 */
@Getter
public class BizException extends RuntimeException {

    private final int code;

    public BizException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.code = errorCode.getCode();
    }

    public BizException(ErrorCode errorCode, String message) {
        super(message);
        this.code = errorCode.getCode();
    }

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }
}
