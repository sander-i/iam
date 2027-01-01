// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.exception;

/**
 * 平台访问拒绝异常（HTTP 403，code=PLATFORM_ACCESS_DENIED）。
 * 继承树见 docs/iam-refactor.md §2 异常处理。
 */
public class PlatformAccessDeniedException extends RuntimeException {

    public PlatformAccessDeniedException(String message) {
        super(message);
    }
}
