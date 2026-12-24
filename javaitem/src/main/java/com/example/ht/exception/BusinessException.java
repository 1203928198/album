package com.example.ht.exception;

import com.example.ht.common.ErrorCode;

public class BusinessException extends RuntimeException {
    private final int code;

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }

    /**
     * 便捷构造器：从 ErrorCode 枚举构建业务异常
     */
    public BusinessException(ErrorCode errorCode) {
        super(errorCode.msg());
        this.code = errorCode.code();
    }

    /**
     * 便捷构造器：从 ErrorCode 枚举构建业务异常，并自定义消息
     */
    public BusinessException(ErrorCode errorCode, String message) {
        super(message != null ? message : errorCode.msg());
        this.code = errorCode.code();
    }

    public int getCode() {
        return code;
    }
}

