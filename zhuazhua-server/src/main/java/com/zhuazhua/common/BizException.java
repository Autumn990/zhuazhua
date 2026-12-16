package com.zhuazhua.common;

import lombok.Getter;

@Getter
public class BizException extends RuntimeException {
    private final int code;

    public BizException(ErrorCode ec) {
        super(ec.getMessage());
        this.code = ec.getCode();
    }

    public BizException(ErrorCode ec, String message) {
        super(message);
        this.code = ec.getCode();
    }

    public BizException(String message) {
        super(message);
        this.code = ErrorCode.BAD_REQUEST.getCode();
    }
}
