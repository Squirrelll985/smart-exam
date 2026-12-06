package com.hrbcu.smartexam.common;

import lombok.Getter;

/**
 * 业务异常，携带可读提示。
 */
@Getter
public class BizException extends RuntimeException {

    private final int code;

    public BizException(String message) {
        this(400, message);
    }

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public static BizException of(String message) {
        return new BizException(message);
    }
}
