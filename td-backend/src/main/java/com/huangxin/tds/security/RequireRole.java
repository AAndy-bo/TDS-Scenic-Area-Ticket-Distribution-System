package com.huangxin.tds.security;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口角色守卫(规格书 6.5 / 8.7).
 * 标注在 Controller 类或方法上, AuthInterceptor 校验当前用户 roleCode 是否在允许列表.
 * 例: @RequireRole({"ADMIN","OPERATOR"})
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {
    String[] value();
}
