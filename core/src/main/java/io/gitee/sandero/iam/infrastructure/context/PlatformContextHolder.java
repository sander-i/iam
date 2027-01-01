// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.context;

/**
 * 平台上下文持有器（ThreadLocal）。由 PlatformContextFilter 在请求进入时写入、结束时清理。
 */
public final class PlatformContextHolder {

    private static final ThreadLocal<PlatformContext> CTX = new ThreadLocal<>();

    private PlatformContextHolder() {
    }

    public static void set(PlatformContext context) {
        CTX.set(context);
    }

    public static PlatformContext get() {
        return CTX.get();
    }

    public static Long platformId() {
        PlatformContext c = CTX.get();
        return c == null ? null : c.getPlatformId();
    }

    public static Long userId() {
        PlatformContext c = CTX.get();
        return c == null ? null : c.getUserId();
    }

    public static boolean isAllPlatform() {
        PlatformContext c = CTX.get();
        return c != null && c.getPlatformId() == null;
    }

    public static boolean isSuperAdmin() {
        PlatformContext c = CTX.get();
        return c != null && c.isSuperAdmin();
    }

    public static void clear() {
        CTX.remove();
    }
}
