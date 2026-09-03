package com.huangxin.tds.common;

import lombok.Getter;

/**
 * 业务异常: 全局异常处理器统一转换为 Result 失败响应
 *
 * @author huangxin 2026-09
 */
@Getter
public class BizException extends RuntimeException {

    private final int code;

    public BizException(ErrorCode errorCode) {
        super(errorCode.getMsg());
        this.code = errorCode.getCode();
    }

    public BizException(int code, String msg) {
        super(msg);
        this.code = code;
    }
}
