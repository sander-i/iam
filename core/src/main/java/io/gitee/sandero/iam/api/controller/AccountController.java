// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.controller;

import lombok.RequiredArgsConstructor;
import io.gitee.sandero.iam.application.aop.OperLog;
import io.gitee.sandero.iam.common.entity.IamAccount;
import io.gitee.sandero.iam.common.entity.IamUser;
import io.gitee.sandero.iam.domain.service.IamAccountService;
import io.gitee.sandero.iam.domain.service.IamUserService;
import io.gitee.sandero.iam.infrastructure.config.AdminAccessInterceptor;
import io.gitee.sandero.iam.infrastructure.context.PlatformContextHolder;
import io.gitee.sandero.iam.infrastructure.permission.RequiresPermission;
import io.gitee.sandero.iam.infrastructure.security.PasswordService;
import io.gitee.sandero.iam.infrastructure.security.SuperAdminResolver;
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
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 账号管理接口（§1 统一身份/账号管理，新模型 iam_account）。
 */
@RestController
@RequestMapping("/api/v1/accounts")
@RequiredArgsConstructor
public class AccountController {

    private static final long CONSOLE_PLATFORM_ID = 1L;

    private final IamAccountService iamAccountService;
    private final IamUserService iamUserService;
    private final PasswordService passwordService;
    private final SuperAdminResolver superAdminResolver;
    private final AdminAccessInterceptor adminAccessInterceptor;

    @GetMapping
    @RequiresPermission("idm:account:list")
    public R<PageResult<IamAccount>> list(@RequestParam(defaultValue = "1") long page,
                                          @RequestParam(defaultValue = "20") long size) {
        Long platformId = PlatformContextHolder.platformId();
        Page<IamAccount> p = iamAccountService.lambdaQuery()
                .eq(IamAccount::getPlatformId, platformId)
                .isNull(IamAccount::getDeleteTime)
                .page(new Page<>(page, size));
        fillUserNames(p.getRecords());
        return R.ok(new PageResult<>(p.getRecords(), p.getTotal(), page, size));
    }

    private void fillUserNames(List<IamAccount> accounts) {
        if (accounts == null || accounts.isEmpty()) {
            return;
        }
        List<Long> userIds = accounts.stream()
                .map(IamAccount::getUserId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (userIds.isEmpty()) {
            return;
        }
        Map<Long, String> nameMap = iamUserService.listByIds(userIds).stream()
                .collect(Collectors.toMap(IamUser::getId, IamUser::getRealName, (a, b) -> a));
        accounts.forEach(a -> {
            if (a.getUserId() != null) {
                a.setUserName(nameMap.get(a.getUserId()));
            }
        });
    }

    /** 新增账号（关联已有用户；密码可空 = 仅 SSO 登录）。 */
    @PostMapping
    @RequiresPermission("idm:account:create")
    @OperLog(module = "账号管理", action = "新增账号")
    public R<IamAccount> create(@RequestBody IamAccount account) {
        Long platformId = PlatformContextHolder.platformId();
        account.setId(null);
        account.setPlatformId(platformId);
        account.setStatus(account.getStatus() == null ? 1 : account.getStatus());
        if (account.getPassword() != null && !account.getPassword().isEmpty()) {
            account.setPassword(passwordService.encode(account.getPassword()));
        } else {
            account.setPassword(null);
        }
        iamAccountService.save(account);
        return R.ok(account);
    }

    /** 编辑账号（密码留空 = 不修改）。 */
    @PutMapping("/{id}")
    @RequiresPermission("idm:account:update")
    @OperLog(module = "账号管理", action = "编辑账号")
    public R<Boolean> update(@PathVariable Long id, @RequestBody IamAccount account) {
        account.setId(id);
        // 禁止通过请求体改平台归属、关联用户与审计字段（防止越权挪动账号、换绑登录身份或复活软删记录）
        account.setPlatformId(null);
        account.setUserId(null);
        account.setCreateTime(null);
        account.setUpdateTime(null);
        account.setDeleteTime(null);
        // 改名同样可提权：白名单按 account_name 判定，控制台平台内把账号改成白名单名即可获得管理端权限
        if (account.getAccountName() != null) {
            IamAccount existing = iamAccountService.getById(id);
            if (existing != null
                    && existing.getPlatformId() != null
                    && existing.getPlatformId() == CONSOLE_PLATFORM_ID
                    && !account.getAccountName().equals(existing.getAccountName())
                    && (adminAccessInterceptor.isAdminAccount(account.getAccountName())
                        || superAdminResolver.isWhitelistedAccountName(account.getAccountName()))) {
                throw new BusinessException("不允许将账号名修改为管理员白名单账号名");
            }
        }
        if (account.getPassword() != null && !account.getPassword().isEmpty()) {
            account.setPassword(passwordService.encode(account.getPassword()));
        } else {
            // 留空不修改：updateById 忽略 null 字段，不会清空原密码
            account.setPassword(null);
        }
        iamAccountService.updateById(account);
        return R.ok(true);
    }

    /** 启用/禁用。 */
    @PutMapping("/{id}/status")
    @RequiresPermission("idm:account:enable-disable")
    @OperLog(module = "账号管理", action = "启停账号")
    public R<Boolean> updateStatus(@PathVariable Long id, @RequestBody IamAccount body) {
        Integer status = body.getStatus();
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException("状态只能为 0 或 1");
        }
        Long platformId = PlatformContextHolder.platformId();
        // 平台上下文存在时按平台限定（防跨租户改状态）；platformId 为 null（ALL 视图）时由写保护拦截器兜底
        boolean updated = iamAccountService.lambdaUpdate()
                .eq(IamAccount::getId, id)
                .eq(platformId != null, IamAccount::getPlatformId, platformId)
                .set(IamAccount::getStatus, status)
                .update();
        if (!updated) {
            throw new BusinessException("账号不存在或不属于当前平台");
        }
        return R.ok(true);
    }

    @DeleteMapping("/{id}")
    @RequiresPermission("idm:account:delete")
    @OperLog(module = "账号管理", action = "删除账号")
    public R<Boolean> delete(@PathVariable Long id) {
        IamAccount account = iamAccountService.getById(id);
        if (account != null && superAdminResolver.isSuperAdmin(account.getUserId(), account.getAccountName())) {
            throw new BusinessException("超级管理员账号不可删除");
        }
        iamAccountService.lambdaUpdate()
                .eq(IamAccount::getId, id)
                .set(IamAccount::getDeleteTime, LocalDateTime.now())
                .update();
        return R.ok(true);
    }
}
