package com.huangxin.tds.common;

/**
 * 越权异常: 映射到 HTTP 403 (规格书 8.7 安全要求).
 * M1 的 @RequireRole 拦截器在数据权限/角色校验不通过时抛出.
 *
 * @author huangxin 2026-09
 */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException() {
        super(ErrorCode.FORBIDDEN.getMsg());
    }

    public ForbiddenException(String message) {
        super(message);
    }
}
