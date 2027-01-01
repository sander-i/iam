// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.gitee.sandero.iam.common.entity.IamRole;

/**
 * 角色域服务（iam_role）。
 */
public interface IamRoleService extends IService<IamRole> {

    /**
     * 取平台默认角色（is_default=1）；缺失/越权直接抛异常（fail fast）。
     */
    IamRole requireDefault(Long platformId);
}
