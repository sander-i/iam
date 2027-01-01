// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.gitee.sandero.iam.common.entity.IamRoleResource;
import io.gitee.sandero.iam.domain.service.IamRoleResourceService;
import io.gitee.sandero.iam.infrastructure.repository.IamRoleResourceMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 角色-资源关联域服务实现。
 */
@Service
public class IamRoleResourceServiceImpl extends ServiceImpl<IamRoleResourceMapper, IamRoleResource>
        implements IamRoleResourceService {

    @Override
    public void grantResources(Long platformId, Long roleId, List<Long> resourceIds) {
        if (resourceIds == null || resourceIds.isEmpty()) {
            return;
        }
        for (Long resourceId : resourceIds) {
            if (resourceId == null) {
                continue;
            }
            Long exist = lambdaQuery()
                    .eq(IamRoleResource::getPlatformId, platformId)
                    .eq(IamRoleResource::getRoleId, roleId)
                    .eq(IamRoleResource::getResourceId, resourceId)
                    .isNull(IamRoleResource::getDeleteTime)
                    .count();
            if (exist != null && exist > 0L) {
                continue;
            }
            IamRoleResource rr = new IamRoleResource();
            rr.setPlatformId(platformId);
            rr.setRoleId(roleId);
            rr.setResourceId(resourceId);
            save(rr);
        }
    }

    @Override
    public void revokeResources(Long platformId, Long roleId, List<Long> resourceIds) {
        if (resourceIds == null || resourceIds.isEmpty()) {
            return;
        }
        for (Long resourceId : resourceIds) {
            if (resourceId == null) {
                continue;
            }
            lambdaUpdate()
                    .eq(IamRoleResource::getPlatformId, platformId)
                    .eq(IamRoleResource::getRoleId, roleId)
                    .eq(IamRoleResource::getResourceId, resourceId)
                    .isNull(IamRoleResource::getDeleteTime)
                    .set(IamRoleResource::getDeleteTime, LocalDateTime.now())
                    .update();
        }
    }
}
