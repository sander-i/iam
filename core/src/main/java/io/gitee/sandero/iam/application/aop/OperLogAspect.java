// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.application.aop;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import io.gitee.sandero.iam.common.entity.IamOperLog;
import io.gitee.sandero.iam.infrastructure.context.PlatformContextHolder;
import io.gitee.sandero.iam.infrastructure.repository.IamOperLogMapper;
import io.gitee.sandero.iam.infrastructure.util.SensitiveDataMasker;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 操作日志切面（§11）：@OperLog 注解的接口写 iam_oper_log，params 统一脱敏。
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class OperLogAspect {

    private final IamOperLogMapper iamOperLogMapper;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Around("@annotation(operLog)")
    public Object around(ProceedingJoinPoint pjp, OperLog operLog) throws Throwable {
        long start = System.currentTimeMillis();
        boolean success = true;
        Object result;
        try {
            result = pjp.proceed();
            return result;
        } catch (Throwable t) {
            success = false;
            throw t;
        } finally {
            try {
                record(pjp, operLog, start, success);
            } catch (Exception e) {
                log.warn("操作日志写入失败：{}", e.getMessage());
            }
        }
    }

    private void record(ProceedingJoinPoint pjp, OperLog operLog, long start, boolean success) {
        HttpServletRequest request = currentRequest();
        Method method = ((MethodSignature) pjp.getSignature()).getMethod();

        IamOperLog entity = new IamOperLog();
        entity.setPlatformId(PlatformContextHolder.platformId());
        entity.setUserId(PlatformContextHolder.userId());
        entity.setModule(operLog.module());
        entity.setAction(operLog.action());
        entity.setMethod(request == null ? null : request.getMethod());
        entity.setPath(request == null ? null : request.getRequestURI());
        entity.setParams(serializeArgs(pjp.getArgs()));
        entity.setResult(success ? 1 : 0);
        entity.setCostMs(System.currentTimeMillis() - start);
        entity.setIp(request == null ? null : clientIp(request));
        entity.setOperTime(LocalDateTime.now());
        iamOperLogMapper.insert(entity);
    }

    private String serializeArgs(Object[] args) {
        if (args == null || args.length == 0) {
            return null;
        }
        List<Object> filtered = new ArrayList<>();
        for (Object arg : args) {
            if (arg instanceof HttpServletRequest || arg instanceof jakarta.servlet.http.HttpServletResponse) {
                continue;
            }
            filtered.add(arg);
        }
        try {
            return SensitiveDataMasker.mask(MAPPER.writeValueAsString(filtered));
        } catch (Exception e) {
            return String.valueOf(filtered);
        }
    }

    private HttpServletRequest currentRequest() {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        return attrs == null ? null : attrs.getRequest();
    }

    private String clientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isEmpty()) {
            return xff.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
