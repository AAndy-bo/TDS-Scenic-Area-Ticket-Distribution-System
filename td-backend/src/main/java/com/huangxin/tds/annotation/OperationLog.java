package com.huangxin.tds.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 操作日志注解(规格书 6.7 / 8.7). 标注在 Service 或 Controller 方法上,
 * OperationLogAspect 自动落 sys_operation_log.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface OperationLog {
    String module() default "";
    String operation() default "";
}
