// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.gitee.sandero.iam.common.entity.IamRoleResource;

import java.util.List;

/**
 * 角色-资源关联域服务（iam_role_resource）。
 */
public interface IamRoleResourceService extends IService<IamRoleResource> {

    /**
     * 授权资源集合（幂等）。
     */
    void grantResources(Long platformId, Long roleId, List<Long> resourceIds);

    /**
     * 撤销资源集合（软删）。
     */
    void revokeResources(Long platformId, Long roleId, List<Long> resourceIds);
}
