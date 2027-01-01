// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * iam_platform
 */
@EqualsAndHashCode(callSuper = true)
@Data
@TableName("iam_platform")
public class IamPlatform extends IamBaseEntity {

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
     * 平台名称
     */
    private String name;

    /**
     * 平台编码
     */
    private String code;

    /**
     * 1=内置(控制台自身) 2=被管平台
     */
    private Integer type;

    /**
     * 1=启用 0=停用
     */
    private Integer status;

    /**
     * 资源同步 1=手动 2=定时 3=事件推送
     */
    private Integer syncMode;

    /**
     * 备注
     */
    private String remark;
}
