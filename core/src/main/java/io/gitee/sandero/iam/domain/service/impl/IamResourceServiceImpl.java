// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import io.gitee.sandero.iam.common.entity.IamResource;
import io.gitee.sandero.iam.domain.service.IamResourceService;
import io.gitee.sandero.iam.infrastructure.context.PlatformContext;
import io.gitee.sandero.iam.infrastructure.context.PlatformContextHolder;
import io.gitee.sandero.iam.infrastructure.repository.IamResourceMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 资源域服务实现。
 */
@Slf4j
@Service
public class IamResourceServiceImpl extends ServiceImpl<IamResourceMapper, IamResource>
        implements IamResourceService {

    @Override
    public List<IamResource> listByPlatform(Long platformId) {
        return lambdaQuery()
                .eq(platformId != null, IamResource::getPlatformId, platformId)
                .isNull(IamResource::getDeleteTime)
                .orderByAsc(IamResource::getSort)
                .list();
    }

    @Override
    public List<IamResource> listMenus(Long platformId) {
        log.debug("listMenus called with platformId: {}", platformId);
        if (platformId == null) {
            return lambdaQuery()
                    .in(IamResource::getType, 1, 2)
                    .eq(IamResource::getVisible, 1)
                    .eq(IamResource::getStatus, 1)
                    .isNull(IamResource::getDeleteTime)
                    .orderByAsc(IamResource::getSort)
                    .list();
        }
        // clear context temporarily to bypass tenant interceptor
        PlatformContext savedCtx = PlatformContextHolder.get();
        try {
            PlatformContextHolder.clear();
            return baseMapper.selectByPlatformNoTenant(platformId).stream()
                    .filter(r -> r.getType() != null && (r.getType() == 1 || r.getType() == 2))
                    .filter(r -> r.getVisible() != null && r.getVisible() == 1)
                    .filter(r -> r.getStatus() != null && r.getStatus() == 1)
                    .collect(Collectors.toList());
        } finally {
            if (savedCtx != null) {
                PlatformContextHolder.set(savedCtx);
            }
        }
    }
}