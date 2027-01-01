// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * iam_role_org
 */
@EqualsAndHashCode(callSuper = true)
@Data
@TableName("iam_role_org")
public class IamRoleOrg extends IamBaseEntity {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    private Long id;

    /**
     * 平台ID
     */
    private Long platformId;

    /**
     * 角色ID
     */
    private Long roleId;

    /**
     * 组织ID
     */
    private Long orgId;
}
