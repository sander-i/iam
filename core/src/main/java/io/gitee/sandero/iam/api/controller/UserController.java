// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.controller;

import lombok.RequiredArgsConstructor;
import io.gitee.sandero.iam.application.aop.OperLog;
import io.gitee.sandero.iam.common.entity.IamPlatformUser;
import io.gitee.sandero.iam.common.entity.IamRole;
import io.gitee.sandero.iam.common.entity.IamUser;
import io.gitee.sandero.iam.common.entity.IamUserRole;
import io.gitee.sandero.iam.domain.service.IamRoleService;
import io.gitee.sandero.iam.domain.service.IamUserRoleService;
import io.gitee.sandero.iam.domain.service.IamUserService;
import io.gitee.sandero.iam.domain.service.PermissionService;
import io.gitee.sandero.iam.domain.service.PlatformUserService;
import io.gitee.sandero.iam.infrastructure.context.PlatformContextHolder;
import io.gitee.sandero.iam.infrastructure.permission.RequiresPermission;
import io.gitee.sandero.iam.infrastructure.repository.IamPlatformUserMapper;
import io.gitee.sandero.iam.infrastructure.security.SuperAdminResolver;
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

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 用户管理接口（§1 统一身份/用户管理，新模型 iam_user + iam_platform_user + iam_user_role）。
 */
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final IamUserService iamUserService;
    private final IamUserRoleService iamUserRoleService;
    private final IamRoleService iamRoleService;
    private final PlatformUserService platformUserService;
    private final PermissionService permissionService;
    private final IamPlatformUserMapper iamPlatformUserMapper;
    private final SuperAdminResolver superAdminResolver;

    /** 当前平台用户列表（经 iam_platform_user）。 */
    @GetMapping
    @RequiresPermission("idm:user:list")
    public R<PageResult<IamUser>> list(@RequestParam(defaultValue = "1") long page,
                                       @RequestParam(defaultValue = "20") long size,
                                       @RequestParam(value = "orgId", required = false) Long orgId) {
        Long platformId = PlatformContextHolder.platformId();
        List<IamPlatformUser> relations = iamPlatformUserMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<IamPlatformUser>()
                        .eq(IamPlatformUser::getPlatformId, platformId)
                        .eq(orgId != null, IamPlatformUser::getOrgId, orgId)
                        .isNull(IamPlatformUser::getDeleteTime));
        if (relations == null || relations.isEmpty()) {
            return R.ok(PageResult.empty(page, size));
        }
        List<Long> userIds = relations.stream().map(IamPlatformUser::getUserId).collect(Collectors.toList());
        Page<IamUser> p = iamUserService.lambdaQuery()
                .in(IamUser::getId, userIds)
                .page(new Page<>(page, size));
        // 回填所属组织（iam_platform_user.orgId）
        java.util.Map<Long, Long> orgMap = relations.stream()
                .filter(r -> r.getOrgId() != null)
                .collect(Collectors.toMap(IamPlatformUser::getUserId, IamPlatformUser::getOrgId, (a, b) -> a));
        for (IamUser u : p.getRecords()) {
            u.setOrgId(orgMap.get(u.getId()));
        }
        return R.ok(new PageResult<>(p.getRecords(), p.getTotal(), page, size));
    }

    /** 用户详情。 */
    @GetMapping("/{id}")
    @RequiresPermission("idm:user:list")
    public R<IamUser> detail(@PathVariable Long id) {
        return R.ok(iamUserService.getById(id));
    }

    /** 用户在当前平台的功能权限码集合。 */
    @GetMapping("/{id}/permissions")
    @RequiresPermission("idm:user:list")
    public R<LinkedHashSet<String>> permissions(@PathVariable Long id) {
        return R.ok(new LinkedHashSet<>(permissionService.loadUserPermissions(id, PlatformContextHolder.platformId())));
    }

    /** 全局用户列表（跨平台，供「加入用户到平台」选择）。 */
    @GetMapping("/global")
    @RequiresPermission("idm:user:list")
    public R<PageResult<IamUser>> global(@RequestParam(defaultValue = "1") long page,
                                         @RequestParam(defaultValue = "20") long size) {
        Page<IamUser> p = iamUserService.lambdaQuery().page(new Page<>(page, size));
        return R.ok(new PageResult<>(p.getRecords(), p.getTotal(), page, size));
    }

    /** 用户所属平台 id 集合（跨平台）。 */
    @GetMapping("/{id}/platforms")
    @RequiresPermission("idm:user:assign")
    public R<ArrayList<Long>> platforms(@PathVariable Long id) {
        return R.ok(new ArrayList<>(platformUserService.listPlatformIds(id)));
    }

    /** 分配平台（覆盖式：先撤销全部，再授予）。 */
    @PostMapping("/{id}/platforms")
    @RequiresPermission("idm:user:assign")
    @OperLog(module = "用户管理", action = "分配平台")
    @Transactional(rollbackFor = Exception.class)
    public R<Boolean> assignPlatforms(@PathVariable Long id,
            @RequestParam(value = "orgId", required = false) Long orgId,
            @RequestBody List<Long> platformIds) {
        // 撤销全部已有平台关系
        List<Long> existing = platformUserService.listPlatformIds(id);
        for (Long pid : existing) {
            platformUserService.removeUser(pid, id);
        }
        // 授予
        for (Long pid : platformIds == null ? java.util.Collections.<Long>emptyList() : platformIds) {
            if (pid != null) {
                platformUserService.addUser(pid, id);
                if (orgId != null && pid.equals(PlatformContextHolder.platformId())) {
                    platformUserService.updateOrgId(id, PlatformContextHolder.platformId(), orgId);
                }
            }
        }
        return R.ok(true);
    }

    @PostMapping
    @RequiresPermission("idm:user:create")
    @OperLog(module = "用户管理", action = "新增用户")
    public R<IamUser> create(@RequestBody IamUser user) {
        user.setId(null);
        user.setStatus(user.getStatus() == null ? 1 : user.getStatus());
        user.setDeleted(0);
        iamUserService.save(user);
        // 加入当前平台
        IamPlatformUser relation = new IamPlatformUser();
        relation.setPlatformId(PlatformContextHolder.platformId());
        relation.setUserId(user.getId());
        relation.setStatus(1);
        relation.setEmpower(1);
        relation.setOrgId(user.getOrgId());
        iamPlatformUserMapper.insert(relation);
        return R.ok(user);
    }

    @PutMapping("/{id}")
    @RequiresPermission("idm:user:update")
    @OperLog(module = "用户管理", action = "编辑用户")
    @Transactional(rollbackFor = Exception.class)
    public R<Boolean> update(@PathVariable Long id, @RequestBody IamUser user) {
        user.setId(id);
        // 禁止通过请求体软删用户（绕过 delete 的超管保护）或篡改审计字段
        user.setDeleted(null);
        user.setCreateTime(null);
        user.setUpdateTime(null);
        // 仅传 orgId 时 iam_user 无字段可更（空 SET 导致 SQL 语法错），跳过主表更新
        boolean onlyOrg = user.getRealName() == null && user.getUserNo() == null && user.getMobile() == null
                && user.getEmail() == null && user.getAvatar() == null && user.getStatus() == null;
        if (!onlyOrg) {
            iamUserService.updateById(user);
        }
        // 同步所属组织到当前平台关系（null 也写入，支持清空组织；前端编辑弹窗总是提交整表单）
        platformUserService.updateOrgId(id, PlatformContextHolder.platformId(), user.getOrgId());
        return R.ok(true);
    }

    @DeleteMapping("/{id}")
    @RequiresPermission("idm:user:delete")
    @OperLog(module = "用户管理", action = "删除用户")
    public R<Boolean> delete(@PathVariable Long id) {
        // 拥有 SUPER_ADMIN 角色的用户（超级管理员）不可删除（超管判定须绕过租户过滤）
        if (superAdminResolver.isSuperAdmin(id, null)) {
            throw new BusinessException("超级管理员用户不可删除");
        }
        // 软删（iam_user 用 deleted=1，不进唯一键）
        iamUserService.lambdaUpdate().eq(IamUser::getId, id).set(IamUser::getDeleted, 1).update();
        return R.ok(true);
    }

    /** 用户角色 id 集合。 */
    @GetMapping("/{id}/roles")
    @RequiresPermission("idm:user:assign")
    public R<ArrayList<Long>> roles(@PathVariable Long id) {
        return R.ok(new ArrayList<>(iamUserRoleService.listRoleIds(PlatformContextHolder.platformId(), id)));
    }

    /** 分配角色（覆盖式）。 */
    @PostMapping("/{id}/roles")
    @RequiresPermission("idm:user:assign")
    @OperLog(module = "用户管理", action = "分配角色")
    @Transactional(rollbackFor = Exception.class)
    public R<Boolean> assignRoles(@PathVariable Long id, @RequestBody List<Long> roleIds) {
        Long platformId = PlatformContextHolder.platformId();
        // 撤销已有
        List<Long> existing = iamUserRoleService.listRoleIds(platformId, id);
        for (Long roleId : existing) {
            iamUserRoleService.revoke(platformId, id, roleId);
        }
        // 授予
        for (Long roleId : roleIds == null ? java.util.Collections.<Long>emptyList() : roleIds) {
            if (roleId != null) {
                iamUserRoleService.grant(platformId, id, roleId);
            }
        }
        // 授权变更后失效该用户权限缓存，避免 5 分钟内仍按旧权限放行
        permissionService.refresh(id, platformId);
        return R.ok(true);
    }
}
