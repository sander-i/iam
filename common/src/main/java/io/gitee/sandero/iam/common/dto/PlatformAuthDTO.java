// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * <p>
 * 平台授权信息 DTO（供 SSO 服务端使用，不含敏感字段）
 * </p>
 *
 * @author sander 2025/10/13
 */
@Data
public class PlatformAuthDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 平台ID
     */
    private Long platformId;

    /**
     * 平台编码
     */
    private String platformCode;

    /**
     * 平台名称
     */
    private String platformName;

    /**
     * 是否启用（平台 status = 1）
     */
    private Boolean enabled;
}
