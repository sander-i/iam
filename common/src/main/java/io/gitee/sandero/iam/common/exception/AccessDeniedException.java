// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.exception;

/**
 * 权限不足异常（HTTP 403，code=ACCESS_DENIED）。
 * 继承树见 docs/iam-refactor.md §2 异常处理。
 */
public class AccessDeniedException extends RuntimeException {

    public AccessDeniedException(String message) {
        super(message);
    }
}
