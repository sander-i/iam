// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.controller;

import lombok.RequiredArgsConstructor;
import io.gitee.sandero.iam.domain.service.PermissionService;
import io.gitee.sandero.iam.infrastructure.context.PlatformContextHolder;
import io.gitee.sandero.iam.infrastructure.permission.RequiresPermission;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.tools.bedrock.http.resp.R;

import java.util.LinkedHashSet;

/**
 * 权限码接口（§3 GET /api/v1/permission/codes）。
 */
@RestController
@RequestMapping("/api/v1/permission")
@RequiredArgsConstructor
public class PermissionCodeController {

    private final PermissionService permissionService;

    @GetMapping("/codes")
    public R<LinkedHashSet<String>> codes() {
        Long userId = PlatformContextHolder.userId();
        Long platformId = PlatformContextHolder.platformId();
        return R.ok(new LinkedHashSet<>(permissionService.loadUserPermissions(userId, platformId)));
    }

    /** 刷新指定用户在当前平台的权限缓存（授权变更后调用）。 */
    @PostMapping("/refresh-user-permissions/{userId}")
    @RequiresPermission("idm:user:assign")
    public R<Boolean> refreshUserPermissions(@PathVariable Long userId) {
        permissionService.refresh(userId, PlatformContextHolder.platformId());
        return R.ok(true);
    }
}
