// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * iam_role
 */
@EqualsAndHashCode(callSuper = true)
@Data
@TableName("iam_role")
public class IamRole extends IamBaseEntity {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    private Long id;

    /**
     * 所属平台,角色不可跨平台
     */
    private Long platformId;

    /**
     * 角色名
     */
    private String name;

    /**
     * 角色编码,平台内唯一
     */
    private String code;

    /**
     * 1=全部 2=本平台 3=本组织及以下 4=本人 5=自定义
     */
    private Integer dataScope;

    /**
     * 该平台默认角色
     */
    private Integer isDefault;

    /**
     * 状态
     */
    private Integer status;

    /**
     * 备注
     */
    private String remark;
}
