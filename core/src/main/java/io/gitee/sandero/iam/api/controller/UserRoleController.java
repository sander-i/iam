// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.controller;

import lombok.RequiredArgsConstructor;
import io.gitee.sandero.iam.application.aop.OperLog;
import io.gitee.sandero.iam.common.entity.IamUserRole;
import io.gitee.sandero.iam.domain.service.IamUserRoleService;
import io.gitee.sandero.iam.domain.service.PermissionService;
import io.gitee.sandero.iam.infrastructure.context.PlatformContextHolder;
import io.gitee.sandero.iam.infrastructure.permission.RequiresPermission;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.tools.bedrock.http.resp.R;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户-角色关系接口（历史路径 /api/v1/userRole/*，供旧版「用户关联角色」「角色关联用户」页使用）。
 * 新页面优先走 /api/v1/assignments 与 /api/v1/users/{id}/roles。
 */
@RestController
@RequestMapping("/api/v1/userRole")
@RequiredArgsConstructor
public class UserRoleController {

    private final IamUserRoleService iamUserRoleService;
    private final PermissionService permissionService;

    /** 关系保存请求体。 */
    public static class UserRoleReq {
        public Long userId;
        public List<Long> roleIds;
        public Long roleId;
        public List<Long> userIds;
    }

    @PostMapping("/userRelRole")
    @RequiresPermission("idm:user:assign")
    public R<LinkedHashMap<String, Object>> userRelRole() {
        LinkedHashMap<String, Object> body = new LinkedHashMap<>();
        body.put("list", relations());
        return R.ok(body);
    }

    @PostMapping("/roleRelUser")
    @RequiresPermission("auth:role:assign")
    public R<LinkedHashMap<String, Object>> roleRelUser() {
        LinkedHashMap<String, Object> body = new LinkedHashMap<>();
        body.put("list", relations());
        return R.ok(body);
    }

    /** 保存某用户的角色（覆盖式）。 */
    @PutMapping("/userRelRole")
    @RequiresPermission("idm:user:assign")
    @OperLog(module = "授权管理", action = "保存用户角色")
    @Transactional(rollbackFor = Exception.class)
    public R<Boolean> saveUserRelRole(@RequestBody UserRoleReq req) {
        if (req == null || req.userId == null) {
            return R.fail("用户不能为空");
        }
        Long platformId = PlatformContextHolder.platformId();
        List<Long> existing = iamUserRoleService.listRoleIds(platformId, req.userId);
        for (Long roleId : existing) {
            iamUserRoleService.revoke(platformId, req.userId, roleId);
        }
        List<Long> roleIds = req.roleIds == null ? java.util.Collections.<Long>emptyList() : req.roleIds;
        for (Long roleId : roleIds) {
            if (roleId != null) {
                iamUserRoleService.grant(platformId, req.userId, roleId);
            }
        }
        permissionService.refresh(req.userId, platformId);
        return R.ok(true);
    }

    /** 保存某角色下的用户（覆盖式）。 */
    @PutMapping("/roleRelUser")
    @RequiresPermission("auth:role:assign")
    @OperLog(module = "授权管理", action = "保存角色用户")
    @Transactional(rollbackFor = Exception.class)
    public R<Boolean> saveRoleRelUser(@RequestBody UserRoleReq req) {
        if (req == null || req.roleId == null) {
            return R.fail("角色不能为空");
        }
        Long platformId = PlatformContextHolder.platformId();
        List<Long> existing = iamUserRoleService.listUserIds(platformId, req.roleId);
        for (Long userId : existing) {
            iamUserRoleService.revoke(platformId, userId, req.roleId);
        }
        List<Long> userIds = req.userIds == null ? java.util.Collections.<Long>emptyList() : req.userIds;
        for (Long userId : userIds) {
            if (userId != null) {
                iamUserRoleService.grant(platformId, userId, req.roleId);
                permissionService.refresh(userId, platformId);
            }
        }
        return R.ok(true);
    }

    private List<Map<String, Object>> relations() {
        Long platformId = PlatformContextHolder.platformId();
        List<IamUserRole> list = iamUserRoleService.lambdaQuery()
                .eq(platformId != null, IamUserRole::getPlatformId, platformId)
                .isNull(IamUserRole::getDeleteTime)
                .list();
        List<Map<String, Object>> rows = new ArrayList<>();
        if (list == null) {
            return rows;
        }
        for (IamUserRole ur : list) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", ur.getId());
            m.put("userId", ur.getUserId());
            m.put("roleId", ur.getRoleId());
            m.put("createTime", ur.getCreateTime());
            m.put("updateTime", ur.getUpdateTime());
            rows.add(m);
        }
        return rows;
    }
}
