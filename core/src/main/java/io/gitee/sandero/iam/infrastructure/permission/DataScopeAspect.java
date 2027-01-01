// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.permission;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import io.gitee.sandero.iam.common.entity.IamRole;
import io.gitee.sandero.iam.domain.service.IamOrgService;
import io.gitee.sandero.iam.domain.service.IamRoleOrgService;
import io.gitee.sandero.iam.domain.service.IamRoleService;
import io.gitee.sandero.iam.domain.service.IamUserRoleService;
import io.gitee.sandero.iam.domain.service.PlatformUserService;
import io.gitee.sandero.iam.infrastructure.context.PlatformContextHolder;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 数据权限切面：基于角色 data_scope 计算行级条件，写入 DataScopeContextHolder，
 * 由 Service/Mapper 在 SQL &lt;if&gt; 中拼接。
 * 依据 docs/iam-refactor.md §4.5。
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class DataScopeAspect {

    private final IamUserRoleService iamUserRoleService;
    private final IamRoleService iamRoleService;
    private final IamOrgService iamOrgService;
    private final IamRoleOrgService iamRoleOrgService;
    private final PlatformUserService platformUserService;

    @Around("@annotation(dataScope)")
    public Object around(ProceedingJoinPoint pjp, DataScope dataScope) throws Throwable {
        try {
            DataScopeContextHolder.set(compute());
            return pjp.proceed();
        } finally {
            DataScopeContextHolder.clear();
        }
    }

    private DataScopeParam compute() {
        if (PlatformContextHolder.isSuperAdmin()) {
            DataScopeParam p = new DataScopeParam();
            p.setAll(true);
            return p;
        }
        Long userId = PlatformContextHolder.userId();
        Long platformId = PlatformContextHolder.platformId();
        if (userId == null || platformId == null) {
            DataScopeParam p = new DataScopeParam();
            p.setAll(false);
            return p;
        }
        List<Long> roleIds = iamUserRoleService.listRoleIds(platformId, userId);
        if (roleIds == null || roleIds.isEmpty()) {
            DataScopeParam p = new DataScopeParam();
            p.setAll(false);
            return p;
        }
        List<IamRole> roles = iamRoleService.listByIds(roleIds);

        boolean all = false;
        boolean self = false;
        Set<Long> orgIds = new LinkedHashSet<>();
        for (IamRole role : roles) {
            Integer scope = role.getDataScope();
            if (scope == null) {
                continue;
            }
            if (scope == 1) {
                all = true;
                break;
            } else if (scope == 4) {
                self = true;
            } else if (scope == 3) {
                Long orgId = platformUserService.getOrgId(userId, platformId);
                if (orgId != null) {
                    orgIds.addAll(iamOrgService.listSubtreeIds(platformId, orgId));
                }
            } else if (scope == 5) {
                orgIds.addAll(iamRoleOrgService.listOrgIds(platformId, role.getId()));
            }
            // scope == 2（本平台）由租户拦截器保证，不拼条件
        }

        DataScopeParam p = new DataScopeParam();
        p.setAll(all);
        p.setSelfUserId(self ? userId : null);
        p.setOrgIds(orgIds.isEmpty() ? null : new ArrayList<>(orgIds));
        return p;
    }
}
