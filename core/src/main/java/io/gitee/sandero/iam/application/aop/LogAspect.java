// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.application.aop;

import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.*;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Arrays;

/**
 * 基于自定义注解的日志切面类
 */
@Aspect
@Component
public class LogAspect {

    private static final Logger logger = LoggerFactory.getLogger(LogAspect.class);

    /**
     * 定义切点表达式，匹配带有@Log注解的方法
     */
    @Pointcut("@annotation(io.gitee.sandero.iam.application.aop.Log)")
    public void logPointCut() {
        // 切点方法，无需实现
    }

    /**
     * 前置通知，在目标方法执行前执行
     *
     * @param joinPoint 连接点
     */
    @Before("logPointCut()")
    public void doBefore(JoinPoint joinPoint) {
        Log logAnnotation = getLogAnnotation(joinPoint);
        if (logAnnotation == null) {
            return;
        }

        String methodName = joinPoint.getSignature().getName();
        String className = joinPoint.getTarget().getClass().getSimpleName();

        logger.info("========== 请求开始 ==========");
        logger.info("执行操作: {}", logAnnotation.value());
        logger.info("执行类方法: {}.{}", className, methodName);
        logger.info("请求参数: {}", Arrays.toString(joinPoint.getArgs()));
    }

    /**
     * 返回通知，在目标方法正常返回后执行
     *
     * @param ret 目标方法的返回值
     */
    @AfterReturning(returning = "ret", pointcut = "logPointCut()")
    public void doAfterReturning(JoinPoint joinPoint, Object ret) {
        Log logAnnotation = getLogAnnotation(joinPoint);
        if (logAnnotation == null) {
            return;
        }

        logger.info("响应结果: {}", ret);
        logger.info("========== 请求结束 ==========");
    }

    /**
     * 环绕通知，围绕目标方法执行
     *
     * @param proceedingJoinPoint 连接点
     * @return 目标方法的执行结果
     * @throws Throwable 可能抛出的异常
     */
    @Around("logPointCut()")
    public Object doAround(ProceedingJoinPoint proceedingJoinPoint) throws Throwable {
        Log logAnnotation = getLogAnnotation(proceedingJoinPoint);
        if (logAnnotation == null) {
            return proceedingJoinPoint.proceed();
        }

        long startTime = System.currentTimeMillis();
        Object result = proceedingJoinPoint.proceed();
        long endTime = System.currentTimeMillis();

        if (logAnnotation.recordTime()) {
            logger.info("方法执行时间: {} ms", endTime - startTime);
        }

        return result;
    }

    /**
     * 异常通知，在目标方法抛出异常后执行
     *
     * @param joinPoint 连接点
     * @param e         异常对象
     */
    @AfterThrowing(pointcut = "logPointCut()", throwing = "e")
    public void doAfterThrowing(JoinPoint joinPoint, Throwable e) {
        Log logAnnotation = getLogAnnotation(joinPoint);
        if (logAnnotation == null) {
            return;
        }

        String methodName = joinPoint.getSignature().getName();
        String className = joinPoint.getTarget().getClass().getSimpleName();

        logger.error("执行操作: {}", logAnnotation.value());
        logger.error("异常信息: {}", e.getMessage());
        logger.error("异常方法: {}.{}", className, methodName);
    }

    /**
     * 获取方法上的@Log注解
     *
     * @param joinPoint 连接点
     * @return Log注解实例
     */
    private Log getLogAnnotation(JoinPoint joinPoint) {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = signature.getMethod();
        return method.getAnnotation(Log.class);
    }
}
