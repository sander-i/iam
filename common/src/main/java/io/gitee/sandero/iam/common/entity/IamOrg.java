// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * iam_org
 */
@EqualsAndHashCode(callSuper = true)
@Data
@TableName("iam_org")
public class IamOrg extends IamBaseEntity {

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
     * 父组织ID
     */
    private Long parentId;

    /**
     * 组织名
     */
    private String name;

    /**
     * 排序
     */
    private Integer sort;

    /**
     * 状态
     */
    private Integer status;
}
