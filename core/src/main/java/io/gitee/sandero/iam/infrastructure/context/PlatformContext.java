// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.context;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 平台上下文（请求级，ThreadLocal 承载）。
 * platformId = null 仅出现在不要求 X-Platform-Id 的白名单端点（PLATFORM_OPTIONAL_PATHS），
 * 例如 /platform/accessible、/auth/admin、/menu/tree。业务请求一律绑定具体平台。
 */
@Getter
@RequiredArgsConstructor
public class PlatformContext {

    /** 当前登录用户 ID（全局 iam_user.id） */
    private final Long userId;

    /** 当前平台 ID；null=无平台上下文（白名单端点） */
    private final Long platformId;

    /** 是否超级管理员 */
    private final boolean superAdmin;
}
