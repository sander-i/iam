// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.security;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 登录用户抽象（供 PlatformContextFilter / PermissionAspect 使用）。
 * 由安全过滤器从 Kisso SSOToken 解析并放入 SecurityUtils。
 */
@Getter
@AllArgsConstructor
public class LoginUser {

    /** 全局用户 ID（iam_user.id） */
    private final Long userId;

    /** 登录账号（SSOToken.issuer） */
    private final String account;

    /** 是否超级管理员（IAM_CONSOLE 平台 SUPER_ADMIN 角色） */
    private final boolean superAdmin;
}
