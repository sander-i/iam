// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.gitee.sandero.iam.common.entity.IamUserRole;

import java.util.List;

/**
 * 用户-角色关联域服务（iam_user_role）。
 */
public interface IamUserRoleService extends IService<IamUserRole> {

    /**
     * 授权：用户须先有 iam_platform_user 记录，角色须属于同一 platform_id。
     */
    void grant(Long platformId, Long userId, Long roleId);

    /**
     * 撤销授权（软删）。
     */
    void revoke(Long platformId, Long userId, Long roleId);

    /** 用户在该平台的角色 id 集合。 */
    List<Long> listRoleIds(Long platformId, Long userId);

    /** 角色在该平台的用户 id 集合。 */
    List<Long> listUserIds(Long platformId, Long roleId);
}
