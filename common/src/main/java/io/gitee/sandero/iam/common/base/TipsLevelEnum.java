// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.base;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.tools.bedrock.http.resp.S;

/**
 * <p>
 * description
 * </p>
 *
 * @author sander 2024/06/28
 */
@Getter
@RequiredArgsConstructor
public enum TipsLevelEnum implements S {

    SUCCESS_LEVEL("00000", "成功"),

    REMIND_LEVEL("10000", "提示"),

    WARNING_LEVEL("20000", "警告"),

    ERROR_LEVEL("30000", "异常");

    private final String code;
    private final String msg;

}
