// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service;

import java.util.Set;

/**
 * 权限码查询域服务（功能权限，供 PermissionAspect 使用）。
 */
public interface PermissionService {

    Set<String> loadUserPermissions(Long userId, Long platformId);

    /**
     * 失效指定用户在该平台的权限缓存（授权变更后调用）。
     */
    void refresh(Long userId, Long platformId);
}
