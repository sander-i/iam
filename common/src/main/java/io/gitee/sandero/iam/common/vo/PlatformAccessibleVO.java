// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 平台切换器可访问平台项。
 */
@Data
public class PlatformAccessibleVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String code;
    private String name;
    /** 是否控制台自身平台（type=1） */
    private boolean console;
}
