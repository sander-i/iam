// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.security;

/**
 * 当前请求登录态持有器（ThreadLocal）。由 PlatformContextFilter 写入、结束时清理。
 */
public final class SecurityUtils {

    private static final ThreadLocal<LoginUser> CURRENT = new ThreadLocal<>();

    private SecurityUtils() {
    }

    public static void set(LoginUser loginUser) {
        CURRENT.set(loginUser);
    }

    public static LoginUser getLoginUserOrNull() {
        return CURRENT.get();
    }

    public static Long getUserIdOrNull() {
        LoginUser u = CURRENT.get();
        return u == null ? null : u.getUserId();
    }

    public static boolean isSuperAdmin() {
        LoginUser u = CURRENT.get();
        return u != null && u.isSuperAdmin();
    }

    public static void clear() {
        CURRENT.remove();
    }
}
