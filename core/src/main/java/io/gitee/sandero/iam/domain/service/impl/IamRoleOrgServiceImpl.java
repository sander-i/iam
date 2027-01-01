// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.gitee.sandero.iam.common.entity.IamRoleOrg;
import io.gitee.sandero.iam.domain.service.IamRoleOrgService;
import io.gitee.sandero.iam.infrastructure.repository.IamRoleOrgMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 角色-自定义组织数据范围实现。
 */
@Service
public class IamRoleOrgServiceImpl extends ServiceImpl<IamRoleOrgMapper, IamRoleOrg>
        implements IamRoleOrgService {

    @Override
    public List<Long> listOrgIds(Long platformId, Long roleId) {
        List<IamRoleOrg> list = lambdaQuery()
                .eq(IamRoleOrg::getPlatformId, platformId)
                .eq(IamRoleOrg::getRoleId, roleId)
                .isNull(IamRoleOrg::getDeleteTime)
                .list();
        return list == null ? java.util.Collections.emptyList()
                : list.stream().map(IamRoleOrg::getOrgId).collect(Collectors.toList());
    }

    @Override
    public void grantOrgs(Long platformId, Long roleId, List<Long> orgIds) {
        if (orgIds == null || orgIds.isEmpty()) {
            return;
        }
        for (Long orgId : orgIds) {
            if (orgId == null) {
                continue;
            }
            Long exist = lambdaQuery()
                    .eq(IamRoleOrg::getPlatformId, platformId)
                    .eq(IamRoleOrg::getRoleId, roleId)
                    .eq(IamRoleOrg::getOrgId, orgId)
                    .isNull(IamRoleOrg::getDeleteTime)
                    .count();
            if (exist != null && exist > 0L) {
                continue;
            }
            IamRoleOrg ro = new IamRoleOrg();
            ro.setPlatformId(platformId);
            ro.setRoleId(roleId);
            ro.setOrgId(orgId);
            save(ro);
        }
    }

    @Override
    public void revokeOrgs(Long platformId, Long roleId, List<Long> orgIds) {
        if (orgIds == null || orgIds.isEmpty()) {
            return;
        }
        for (Long orgId : orgIds) {
            if (orgId == null) {
                continue;
            }
            lambdaUpdate()
                    .eq(IamRoleOrg::getPlatformId, platformId)
                    .eq(IamRoleOrg::getRoleId, roleId)
                    .eq(IamRoleOrg::getOrgId, orgId)
                    .isNull(IamRoleOrg::getDeleteTime)
                    .set(IamRoleOrg::getDeleteTime, LocalDateTime.now())
                    .update();
        }
    }
}
