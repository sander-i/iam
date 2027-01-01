// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.gitee.sandero.iam.common.entity.IamRoleOrg;

import java.util.List;

/**
 * 角色-自定义组织数据范围（iam_role_org，data_scope=5）。
 */
public interface IamRoleOrgService extends IService<IamRoleOrg> {

    List<Long> listOrgIds(Long platformId, Long roleId);

    void grantOrgs(Long platformId, Long roleId, List<Long> orgIds);

    void revokeOrgs(Long platformId, Long roleId, List<Long> orgIds);
}
