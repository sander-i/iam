// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * iam_user_role
 */
@EqualsAndHashCode(callSuper = true)
@Data
@TableName("iam_user_role")
public class IamUserRole extends IamBaseEntity {

    private static final long serialVersionUID = 1L;

    /**
     * 创建人
     */
    private Long createBy;

    /**
     * 主键
     */
    private Long id;

    /**
     * 冗余,与role.platform_id一致
     */
    private Long platformId;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 角色ID
     */
    private Long roleId;
}
