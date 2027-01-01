// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.permission;

/**
 * 数据权限参数持有器（ThreadLocal）。由 DataScopeAspect 写入、结束时清理。
 */
public final class DataScopeContextHolder {

    private static final ThreadLocal<DataScopeParam> HOLDER = new ThreadLocal<>();

    private DataScopeContextHolder() {
    }

    public static void set(DataScopeParam param) {
        HOLDER.set(param);
    }

    public static DataScopeParam get() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
