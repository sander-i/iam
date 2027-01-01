// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.application.aop;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 自定义日志记录注解
 * 可以应用于方法上，用于AOP切面拦截并记录日志
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Log {
    
    /**
     * 日志描述信息
     * @return 描述内容
     */
    String value() default "";
    
    /**
     * 是否记录方法执行时间
     * @return true-记录, false-不记录
     */
    boolean recordTime() default true;
}
