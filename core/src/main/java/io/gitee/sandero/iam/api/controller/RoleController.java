// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.controller;

import lombok.RequiredArgsConstructor;
import io.gitee.sandero.iam.application.aop.OperLog;
import io.gitee.sandero.iam.common.entity.IamRole;
import io.gitee.sandero.iam.common.entity.IamRoleResource;
import io.gitee.sandero.iam.common.entity.IamUser;
import io.gitee.sandero.iam.domain.service.IamRoleOrgService;
import io.gitee.sandero.iam.domain.service.IamRoleResourceService;
import io.gitee.sandero.iam.domain.service.IamRoleService;
import io.gitee.sandero.iam.domain.service.IamUserRoleService;
import io.gitee.sandero.iam.domain.service.IamUserService;
import io.gitee.sandero.iam.domain.service.PermissionService;
import io.gitee.sandero.iam.infrastructure.context.PlatformContextHolder;
import io.gitee.sandero.iam.infrastructure.permission.RequiresPermission;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.gitee.sandero.iam.common.vo.PageResult;
import org.springframework.web.bind.annotation.RequestParam;
import org.tools.bedrock.http.resp.R;
import org.tools.bedrock.exception.BusinessException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 角色管理接口（§1 统一权限/角色管理，新模型 iam_role + iam_role_resource）。
 */
@RestController
@RequestMapping("/api/v1/roles")
@RequiredArgsConstructor
public class RoleController {

    private final IamRoleService iamRoleService;
    private final IamRoleResourceService iamRoleResourceService;
    private final IamUserRoleService iamUserRoleService;
    private final IamUserService iamUserService;
    private final PermissionService permissionService;
    private final IamRoleOrgService iamRoleOrgService;

    @GetMapping
    @RequiresPermission("auth:role:list")
    public R<PageResult<IamRole>> list(@RequestParam(defaultValue = "1") long page,
                                       @RequestParam(defaultValue = "20") long size) {
        Long platformId = PlatformContextHolder.platformId();
        Page<IamRole> p = iamRoleService.lambdaQuery()
                .eq(IamRole::getPlatformId, platformId)
                .isNull(IamRole::getDeleteTime)
                .page(new Page<>(page, size));
        return R.ok(new PageResult<>(p.getRecords(), p.getTotal(), page, size));
    }

    /** 角色详情。 */
    @GetMapping("/{id}")
    @RequiresPermission("auth:role:list")
    public R<IamRole> detail(@PathVariable Long id) {
        return R.ok(iamRoleService.getById(id));
    }

    @PostMapping
    @RequiresPermission("auth:role:create")
    @OperLog(module = "角色管理", action = "新增角色")
    public R<IamRole> create(@RequestBody IamRole role) {
        Long platformId = PlatformContextHolder.platformId();
        role.setId(null);
        role.setPlatformId(platformId);
        role.setStatus(role.getStatus() == null ? 1 : role.getStatus());
        role.setDataScope(role.getDataScope() == null ? 4 : role.getDataScope());
        iamRoleService.save(role);
        return R.ok(role);
    }

    @PutMapping("/{id}")
    @RequiresPermission("auth:role:update")
    @OperLog(module = "角色管理", action = "编辑角色")
    public R<Boolean> update(@PathVariable Long id, @RequestBody IamRole role) {
        role.setId(id);
        iamRoleService.updateById(role);
        return R.ok(true);
    }

    @DeleteMapping("/{id}")
    @RequiresPermission("auth:role:delete")
    @OperLog(module = "角色管理", action = "删除角色")
    public R<Boolean> delete(@PathVariable Long id) {
        IamRole role = iamRoleService.getById(id);
        if (role != null && "SUPER_ADMIN".equals(role.getCode())) {
            throw new BusinessException("超级管理员角色不可删除");
        }
        iamRoleService.lambdaUpdate()
                .eq(IamRole::getId, id)
                .set(IamRole::getDeleteTime, LocalDateTime.now())
                .update();
        return R.ok(true);
    }

    /** 角色已授权资源 id 集合。 */
    @GetMapping("/{id}/resources")
    @RequiresPermission("auth:role:assign")
    public R<ArrayList<Long>> resources(@PathVariable Long id) {
        List<IamRoleResource> list = iamRoleResourceService.lambdaQuery()
                .eq(IamRoleResource::getRoleId, id)
                .isNull(IamRoleResource::getDeleteTime)
                .list();
        ArrayList<Long> result = new ArrayList<>();
        if (list != null) {
            list.stream().map(IamRoleResource::getResourceId).forEach(result::add);
        }
        return R.ok(result);
    }

    /** 授权资源（整体覆盖：先撤销全部再授予）。 */
    @PostMapping("/{id}/resources")
    @RequiresPermission("auth:role:assign")
    @OperLog(module = "角色管理", action = "分配资源")
    public R<Boolean> assignResources(@PathVariable Long id, @RequestBody List<Long> resourceIds) {
        Long platformId = PlatformContextHolder.platformId();
        // 撤销全部已有授权
        iamRoleResourceService.lambdaUpdate()
                .eq(IamRoleResource::getPlatformId, platformId)
                .eq(IamRoleResource::getRoleId, id)
                .isNull(IamRoleResource::getDeleteTime)
                .set(IamRoleResource::getDeleteTime, LocalDateTime.now())
                .update();
        // 重新授予
        iamRoleResourceService.grantResources(platformId, id, resourceIds);
        return R.ok(true);
    }

    /** 解绑角色部分资源（软删指定资源）。 */
    @DeleteMapping("/{id}/resources")
    @RequiresPermission("auth:role:assign")
    @OperLog(module = "角色管理", action = "解绑资源")
    public R<Boolean> unbindResources(@PathVariable Long id, @RequestBody List<Long> resourceIds) {
        iamRoleResourceService.revokeResources(PlatformContextHolder.platformId(), id, resourceIds);
        return R.ok(true);
    }

    /** 角色下的用户列表。 */
    @GetMapping("/{id}/users")
    @RequiresPermission("auth:role:assign")
    public R<ArrayList<IamUser>> users(@PathVariable Long id) {
        Long platformId = PlatformContextHolder.platformId();
        List<Long> userIds = iamUserRoleService.listUserIds(platformId, id);
        if (userIds == null || userIds.isEmpty()) {
            return R.ok(new ArrayList<>());
        }
        return R.ok(new ArrayList<>(iamUserService.listByIds(userIds)));
    }

    /** 角色分配用户（覆盖式）。 */
    @PostMapping("/{id}/users/batch")
    @RequiresPermission("auth:role:assign")
    @OperLog(module = "角色管理", action = "分配用户")
    @Transactional(rollbackFor = Exception.class)
    public R<Boolean> assignUsers(@PathVariable Long id, @RequestBody List<Long> userIds) {
        Long platformId = PlatformContextHolder.platformId();
        List<Long> existing = iamUserRoleService.listUserIds(platformId, id);
        for (Long uid : existing) {
            iamUserRoleService.revoke(platformId, uid, id);
        }
        for (Long uid : userIds == null ? java.util.Collections.<Long>emptyList() : userIds) {
            if (uid != null) {
                iamUserRoleService.grant(platformId, uid, id);
                permissionService.refresh(uid, platformId);
            }
        }
        return R.ok(true);
    }

    /** 角色-自定义组织数据范围（data_scope=5）：已选组织 id 集合。 */
    @GetMapping("/{id}/orgs")
    @RequiresPermission("auth:role:assign")
    public R<ArrayList<Long>> orgs(@PathVariable Long id) {
        Long platformId = PlatformContextHolder.platformId();
        return R.ok(new ArrayList<>(iamRoleOrgService.listOrgIds(platformId, id)));
    }

    /** 角色-自定义组织数据范围（整体覆盖）。 */
    @PostMapping("/{id}/orgs")
    @RequiresPermission("auth:role:assign")
    @OperLog(module = "角色管理", action = "分配自定义组织")
    public R<Boolean> assignOrgs(@PathVariable Long id, @RequestBody List<Long> orgIds) {
        Long platformId = PlatformContextHolder.platformId();
        List<Long> existing = iamRoleOrgService.listOrgIds(platformId, id);
        iamRoleOrgService.revokeOrgs(platformId, id, existing);
        iamRoleOrgService.grantOrgs(platformId, id, orgIds == null ? java.util.Collections.<Long>emptyList() : orgIds);
        return R.ok(true);
    }
}