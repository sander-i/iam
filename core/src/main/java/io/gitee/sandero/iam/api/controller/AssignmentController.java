// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.controller;

import lombok.RequiredArgsConstructor;
import io.gitee.sandero.iam.application.aop.OperLog;
import io.gitee.sandero.iam.common.entity.IamRoleResource;
import io.gitee.sandero.iam.domain.service.IamRoleResourceService;
import io.gitee.sandero.iam.domain.service.IamUserRoleService;
import io.gitee.sandero.iam.infrastructure.context.PlatformContextHolder;
import io.gitee.sandero.iam.infrastructure.permission.RequiresPermission;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.tools.bedrock.http.resp.R;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 授权管理接口（§1 统一权限/授权管理）。
 * targetType=role → 授权对象为资源 id（iam_role_resource）；
 * targetType=user → 授权对象为角色 id（iam_user_role）。
 * POST 覆盖式授权，DELETE 撤销指定授权。
 */
@RestController
@RequestMapping("/api/v1/assignments")
@RequiredArgsConstructor
public class AssignmentController {

    private final IamUserRoleService iamUserRoleService;
    private final IamRoleResourceService iamRoleResourceService;

    /** 授权请求体（public 字段供 Jackson 反序列化）。 */
    public static class AssignmentReq {
        public String targetType;
        public Long targetId;
        public List<Long> objectIds;
    }

    @GetMapping
    @RequiresPermission("auth:assign:view")
    public R<ArrayList<Long>> list(@RequestParam String targetType, @RequestParam Long targetId) {
        Long platformId = PlatformContextHolder.platformId();
        if ("user".equalsIgnoreCase(targetType)) {
            return R.ok(new ArrayList<>(iamUserRoleService.listRoleIds(platformId, targetId)));
        }
        List<IamRoleResource> list = iamRoleResourceService.lambdaQuery()
                .eq(IamRoleResource::getPlatformId, platformId)
                .eq(IamRoleResource::getRoleId, targetId)
                .isNull(IamRoleResource::getDeleteTime)
                .list();
        ArrayList<Long> result = new ArrayList<>();
        if (list != null) {
            list.stream().map(IamRoleResource::getResourceId).forEach(result::add);
        }
        return R.ok(result);
    }

    @PostMapping
    @RequiresPermission("auth:assign:grant")
    @OperLog(module = "授权管理", action = "授权")
    @Transactional(rollbackFor = Exception.class)
    public R<Boolean> grant(@RequestBody AssignmentReq req) {
        Long platformId = PlatformContextHolder.platformId();
        List<Long> ids = req == null || req.objectIds == null ? Collections.emptyList() : req.objectIds;
        if (req == null || req.targetId == null) {
            return R.fail("授权目标不能为空");
        }
        if ("user".equalsIgnoreCase(req.targetType)) {
            // 用户-角色：覆盖式
            List<Long> existing = iamUserRoleService.listRoleIds(platformId, req.targetId);
            for (Long roleId : existing) {
                iamUserRoleService.revoke(platformId, req.targetId, roleId);
            }
            for (Long roleId : ids) {
                if (roleId != null) {
                    iamUserRoleService.grant(platformId, req.targetId, roleId);
                }
            }
        } else {
            // 角色-资源：覆盖式
            iamRoleResourceService.lambdaUpdate()
                    .eq(IamRoleResource::getPlatformId, platformId)
                    .eq(IamRoleResource::getRoleId, req.targetId)
                    .isNull(IamRoleResource::getDeleteTime)
                    .set(IamRoleResource::getDeleteTime, java.time.LocalDateTime.now())
                    .update();
            iamRoleResourceService.grantResources(platformId, req.targetId, ids);
        }
        return R.ok(true);
    }

    @DeleteMapping
    @RequiresPermission("auth:assign:revoke")
    @OperLog(module = "授权管理", action = "撤销授权")
    public R<Boolean> revoke(@RequestBody AssignmentReq req) {
        Long platformId = PlatformContextHolder.platformId();
        if (req == null || req.targetId == null || req.objectIds == null) {
            return R.fail("撤销目标不能为空");
        }
        if ("user".equalsIgnoreCase(req.targetType)) {
            for (Long roleId : req.objectIds) {
                if (roleId != null) {
                    iamUserRoleService.revoke(platformId, req.targetId, roleId);
                }
            }
        } else {
            iamRoleResourceService.revokeResources(platformId, req.targetId, req.objectIds);
        }
        return R.ok(true);
    }
}
