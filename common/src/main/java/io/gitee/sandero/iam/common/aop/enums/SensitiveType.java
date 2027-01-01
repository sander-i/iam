// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.aop.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * <p>
 * description
 * </p>
 *
 * @author sander 2024/02/13
 */
@Getter
@RequiredArgsConstructor
public enum SensitiveType {

    NORMAL("normal", "普通"),
    PHONE("phone", "电话"),
    EMAIL("email", "邮箱"),
    ADDRESS("address", "地址");

    private final String type;
    private final String message;

}
