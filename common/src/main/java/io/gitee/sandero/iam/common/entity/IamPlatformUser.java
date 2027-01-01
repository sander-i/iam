// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * iam_platform_user
 */
@EqualsAndHashCode(callSuper = true)
@Data
@TableName("iam_platform_user")
public class IamPlatformUser extends IamBaseEntity {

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
     * 平台ID
     */
    private Long platformId;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 所属组织(iam_org.id)
     */
    private Long orgId;

    /**
     * 1=正常 0=该平台内禁用
     */
    private Integer status;

    /**
     * OAuth同意 0=未授权 1=已授权
     */
    private Integer empower;
}
