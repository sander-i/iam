// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import io.gitee.sandero.iam.common.entity.IamAccount;
import io.gitee.sandero.iam.infrastructure.repository.IamAccountMapper;
import io.gitee.sandero.iam.infrastructure.repository.IamRoleMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 超级管理员判定：账号白名单（iam.super-admin.accounts）或 IAM_CONSOLE 平台内的
 * SUPER_ADMIN 角色（iam.super-admin.role-codes）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SuperAdminResolver {

    private static final long CONSOLE_PLATFORM_ID = 1L;

    @Value("${iam.super-admin.accounts:admin}")
    private String superAdminAccounts;

    @Value("${iam.super-admin.role-codes:SUPER_ADMIN}")
    private String superAdminRoleCodes;

    private final IamRoleMapper iamRoleMapper;
    private final IamAccountMapper iamAccountMapper;

    /** 配置项只在启动时解析一次：isSuperAdmin 在每个请求的热路径上调用，避免重复切分字符串。 */
    private Set<String> accounts;
    private Set<String> roleCodes;

    @jakarta.annotation.PostConstruct
    void initConfig() {
        this.accounts = split(superAdminAccounts);
        this.roleCodes = split(superAdminRoleCodes);
    }

    public boolean isSuperAdmin(Long userId, String account) {
        if (userId == null) {
            return false;
        }
        // 角色判定优先：命中即返回，避免每次请求都再查一次控制台白名单账号绑定
        Set<String> codes = roleCodes;
        if (codes != null && !codes.isEmpty()) {
            try {
                List<String> roleCodeList = iamRoleMapper.selectRoleCodesByUserAndPlatform(userId, CONSOLE_PLATFORM_ID);
                if (roleCodeList != null && roleCodeList.stream().anyMatch(codes::contains)) {
                    return true;
                }
            } catch (Exception e) {
                log.warn("超管角色校验失败 userId={}: {}", userId, e.getMessage());
            }
        }
        // 账号白名单仅在 IAM_CONSOLE 平台存在归属当前用户的同名有效账号时生效：
        // account_name 仅平台内唯一，否则控制台成员在自建平台注册同名账号即可获得超级管理员权限。
        return account != null && accounts != null && accounts.contains(account)
                && isConsoleAccount(userId, account);
    }

    /** 账号名是否命中超管白名单（仅名称匹配，供编辑账号时阻止改名提权）。 */
    public boolean isWhitelistedAccountName(String account) {
        return account != null && accounts != null && accounts.contains(account);
    }

    /** 当前用户在 IAM_CONSOLE 平台内是否存在 account_name 匹配且有效的同名账号。 */
    private boolean isConsoleAccount(Long userId, String account) {
        try {
            IamAccount acc = iamAccountMapper.selectByPlatformAndName(CONSOLE_PLATFORM_ID, account);
            return acc != null
                    && userId.equals(acc.getUserId())
                    && Integer.valueOf(1).equals(acc.getStatus());
        } catch (Exception e) {
            log.warn("校验控制台账号绑定失败 userId={}: {}", userId, e.getMessage());
            return false;
        }
    }

    private Set<String> split(String value) {
        if (value == null || value.trim().isEmpty()) {
            return Collections.emptySet();
        }
        Set<String> result = new LinkedHashSet<>();
        for (String part : value.split(",")) {
            String item = part.trim();
            if (!item.isEmpty()) {
                result.add(item);
            }
        }
        return result;
    }
}
