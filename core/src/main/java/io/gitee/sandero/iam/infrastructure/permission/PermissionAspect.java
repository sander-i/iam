// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.permission;

import lombok.RequiredArgsConstructor;
import io.gitee.sandero.iam.common.exception.AccessDeniedException;
import io.gitee.sandero.iam.domain.service.PermissionService;
import io.gitee.sandero.iam.infrastructure.context.PlatformContext;
import io.gitee.sandero.iam.infrastructure.context.PlatformContextHolder;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * 功能权限切面：校验 @RequiresPermission 权限码。
 */
@Aspect
@Component
@RequiredArgsConstructor
public class PermissionAspect {

    private final PermissionService permissionService;

    @Around("@annotation(requiresPermission)")
    public Object around(ProceedingJoinPoint pjp, RequiresPermission requiresPermission) throws Throwable {
        if (PlatformContextHolder.isSuperAdmin()) {
            return pjp.proceed();
        }
        PlatformContext ctx = PlatformContextHolder.get();
        if (ctx == null) {
            throw new AccessDeniedException("未登录或平台上下文缺失");
        }
        Set<String> perms = permissionService.loadUserPermissions(ctx.getUserId(), ctx.getPlatformId());
        if (perms == null || !perms.contains(requiresPermission.value())) {
            throw new AccessDeniedException("无权限: " + requiresPermission.value());
        }
        return pjp.proceed();
    }
}
