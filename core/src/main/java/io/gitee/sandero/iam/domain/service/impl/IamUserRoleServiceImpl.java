// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import io.gitee.sandero.iam.common.entity.IamRole;
import io.gitee.sandero.iam.common.entity.IamUserRole;
import io.gitee.sandero.iam.domain.service.IamRoleService;
import io.gitee.sandero.iam.domain.service.IamUserRoleService;
import io.gitee.sandero.iam.infrastructure.repository.IamPlatformUserMapper;
import io.gitee.sandero.iam.infrastructure.repository.IamUserRoleMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.tools.bedrock.exception.BusinessException;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 用户-角色关联域服务实现。
 */
@Service
@RequiredArgsConstructor
public class IamUserRoleServiceImpl extends ServiceImpl<IamUserRoleMapper, IamUserRole>
        implements IamUserRoleService {

    private final IamPlatformUserMapper iamPlatformUserMapper;
    private final IamRoleService iamRoleService;

    /** 请求级角色查询缓存属性名（只缓存查询结果，随请求结束销毁，不做跨请求缓存）。 */
    private static final String GRANT_ROLE_CACHE = IamUserRoleServiceImpl.class.getName() + ".grantRoleCache";

    @Override
    public void grant(Long platformId, Long userId, Long roleId) {
        Long access = iamPlatformUserMapper.countActiveAccess(platformId, userId);
        if (access == null || access <= 0L) {
            throw new BusinessException("用户未加入该平台，无法授予角色");
        }
        // 角色必须属于同一平台：防止把其它平台（含控制台 SUPER_ADMIN）的角色授予本平台用户
        IamRole role = findRole(roleId);
        if (role == null || role.getDeleteTime() != null || !platformId.equals(role.getPlatformId())) {
            throw new BusinessException("角色不属于当前平台，无法授予");
        }
        // 停用角色不再授予：否则会产生“无角色编码、但角色资源仍生效”的授权
        if (role.getStatus() == null || role.getStatus() != 1) {
            throw new BusinessException("角色已停用，无法授予");
        }
        IamUserRole exist = lambdaQuery()
                .eq(IamUserRole::getPlatformId, platformId)
                .eq(IamUserRole::getUserId, userId)
                .eq(IamUserRole::getRoleId, roleId)
                .isNull(IamUserRole::getDeleteTime)
                .one();
        if (exist != null) {
            return;
        }
        IamUserRole ur = new IamUserRole();
        ur.setPlatformId(platformId);
        ur.setUserId(userId);
        ur.setRoleId(roleId);
        save(ur);
    }

    /**
     * 查询角色：同一请求内按 roleId 复用查询结果，避免覆盖式授权的 userId 循环对同一角色重复查库。
     * 仅缓存查询结果，平台/软删/状态校验仍由 {@link #grant} 每次执行；非 Web 调用（无请求上下文）直查数据库。
     */
    @SuppressWarnings("unchecked")
    private IamRole findRole(Long roleId) {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return iamRoleService.getById(roleId);
        }
        Map<Long, IamRole> cache = (Map<Long, IamRole>) attrs.getAttribute(GRANT_ROLE_CACHE, RequestAttributes.SCOPE_REQUEST);
        if (cache == null) {
            cache = new HashMap<>();
            attrs.setAttribute(GRANT_ROLE_CACHE, cache, RequestAttributes.SCOPE_REQUEST);
        }
        IamRole cached = cache.get(roleId);
        if (cached != null) {
            return cached;
        }
        IamRole role = iamRoleService.getById(roleId);
        if (role != null) {
            cache.put(roleId, role);
        }
        return role;
    }

    @Override
    public void revoke(Long platformId, Long userId, Long roleId) {
        lambdaUpdate()
                .eq(IamUserRole::getPlatformId, platformId)
                .eq(IamUserRole::getUserId, userId)
                .eq(IamUserRole::getRoleId, roleId)
                .isNull(IamUserRole::getDeleteTime)
                .set(IamUserRole::getDeleteTime, LocalDateTime.now())
                .update();
    }

    @Override
    public List<Long> listRoleIds(Long platformId, Long userId) {
        List<IamUserRole> list = lambdaQuery()
                .eq(IamUserRole::getPlatformId, platformId)
                .eq(IamUserRole::getUserId, userId)
                .isNull(IamUserRole::getDeleteTime)
                .list();
        return list == null ? java.util.Collections.emptyList()
                : list.stream().map(IamUserRole::getRoleId).collect(Collectors.toList());
    }

    @Override
    public List<Long> listUserIds(Long platformId, Long roleId) {
        List<IamUserRole> list = lambdaQuery()
                .eq(IamUserRole::getPlatformId, platformId)
                .eq(IamUserRole::getRoleId, roleId)
                .isNull(IamUserRole::getDeleteTime)
                .list();
        return list == null ? java.util.Collections.emptyList()
                : list.stream().map(IamUserRole::getUserId).collect(Collectors.toList());
    }
}
