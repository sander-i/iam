// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import io.gitee.sandero.iam.common.entity.IamAccount;
import io.gitee.sandero.iam.common.entity.IamPlatformUser;
import io.gitee.sandero.iam.common.entity.IamRole;
import io.gitee.sandero.iam.common.entity.IamUser;
import io.gitee.sandero.iam.common.entity.IamUserRole;
import io.gitee.sandero.iam.domain.service.IamAccountService;
import io.gitee.sandero.iam.domain.service.IamPlatformService;
import io.gitee.sandero.iam.domain.service.IamRoleService;
import io.gitee.sandero.iam.domain.service.IamUserRoleService;
import io.gitee.sandero.iam.domain.service.IamUserService;
import io.gitee.sandero.iam.infrastructure.repository.IamAccountMapper;
import io.gitee.sandero.iam.infrastructure.repository.IamPlatformUserMapper;
import io.gitee.sandero.iam.infrastructure.security.PasswordService;
import io.gitee.sandero.iam.infrastructure.security.WeakPasswordChecker;
import io.gitee.sandero.iam.infrastructure.util.RedisUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.tools.bedrock.exception.BusinessException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/**
 * 账号域服务实现。
 * 依据 docs/iam-refactor.md §6.3（缺陷 1/2/3 修复）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IamAccountServiceImpl extends ServiceImpl<IamAccountMapper, IamAccount>
        implements IamAccountService {

    private final PasswordService passwordService;
    private final RedisUtil redisUtil;
    private final IamPlatformService iamPlatformService;
    private final IamUserService iamUserService;
    private final IamRoleService iamRoleService;
    private final IamUserRoleService iamUserRoleService;
    private final IamPlatformUserMapper iamPlatformUserMapper;

    @Override
    public Long verifyCredentials(Long platformId, String accountName, String password) {
        // 登录失败锁定（§11）：失败 ≥5 次锁 15 分钟
        String lockKey = "iam:login_fail:" + platformId + ":" + accountName;
        try {
            String cnt = redisUtil.get(lockKey);
            if (cnt != null && Integer.parseInt(cnt) >= 5) {
                throw new BusinessException("登录失败次数过多，请 15 分钟后再试");
            }
        } catch (NumberFormatException ignore) {
            // 非数字视为无锁定
        }
        IamAccount account = baseMapper.selectByPlatformAndName(platformId, accountName);
        if (account == null) {
            incrLoginFail(lockKey);
            return 0L;
        }
        if (account.getPassword() == null) {
            throw new BusinessException("该账号仅支持 SSO 登录");
        }
        boolean ok = passwordService.matches(password, account.getPassword());
        if (!ok) {
            incrLoginFail(lockKey);
            return 0L;
        }
        // 状态判定放在密码校验之后：避免未认证调用者通过「账号已停用」探知账号是否存在
        if (Integer.valueOf(0).equals(account.getStatus())) {
            throw new BusinessException("账号已停用");
        }
        try { redisUtil.delete(lockKey); } catch (Exception ignore) { }
        return account.getId();
    }

    private void incrLoginFail(String lockKey) {
        try {
            Long n = redisUtil.incr(lockKey);
            if (n != null && n == 1L) {
                redisUtil.expire(lockKey, 900L); // TTL 15 分钟
            }
        } catch (Exception ignore) {
            // 锁定服务不可用时放行登录判定，避免锁死
        }
    }

    @Override
    public Long verifyCredentialsByCode(String platformCode, String account, String password) {
        Long platformId = iamPlatformService.requireIdByCode(platformCode);
        Long accountId = verifyCredentials(platformId, account, password);
        if (accountId == null || accountId <= 0L) {
            throw new BusinessException("帐号或密码有误！");
        }
        IamUser user = getAccountUser(accountId);
        if (user == null) {
            throw new BusinessException("账号未关联用户档案！");
        }
        // 登录事件由 AuthController.recordLogin 统一发布，避免与同步聚合重复计数
        return user.getId();
    }

    @Override
    public IamUser getAccountUser(Long accountId) {
        if (accountId == null) {
            return null;
        }
        IamAccount account = getById(accountId);
        if (account == null || account.getUserId() == null) {
            return null;
        }
        return iamUserService.getById(account.getUserId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public IamAccount register(String platformCode, String username, String password, String mobile, String email) {
        String mobileTrim = mobile == null ? "" : mobile.trim();
        String emailTrim = email == null ? "" : email.trim();
        if (mobileTrim.isEmpty() && emailTrim.isEmpty()) {
            throw new BusinessException("手机号或邮箱至少填写一项");
        }
        Long platformId = iamPlatformService.requireIdByCode(platformCode);

        // 1) 全局用户 iam_user（user_no 全局唯一，禁止复用）
        IamUser user = new IamUser();
        user.setUserNo("U" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase());
        user.setRealName(username);
        user.setMobile(mobileTrim.isEmpty() ? null : mobileTrim);
        user.setEmail(emailTrim.isEmpty() ? null : emailTrim);
        user.setStatus(1);
        user.setDeleted(0);
        iamUserService.save(user);

        // 2) 该平台账号 iam_account（唯一键 platform_id+account_name；显式 platform_id，注册为引导期写入）
        IamAccount account = new IamAccount();
        account.setUserId(user.getId());
        account.setPlatformId(platformId);
        account.setAccountName(username);
        if (WeakPasswordChecker.isWeak(password)) {
            throw new BusinessException("密码过于简单，请更换");
        }
        account.setPassword(passwordService.encode(password));
        account.setStatus(1);
        save(account);

        // 3) 平台-用户关系 iam_platform_user（自助注册默认已授权 empower=1）
        IamPlatformUser platformUser = new IamPlatformUser();
        platformUser.setPlatformId(platformId);
        platformUser.setUserId(user.getId());
        platformUser.setStatus(1);
        platformUser.setEmpower(1);
        iamPlatformUserMapper.insert(platformUser);

        // 4) 默认角色（替代硬编码 roleId=2L；缺失直接抛异常，绝不建零角色用户 —— 缺陷 2/3 修复）
        IamRole def = iamRoleService.requireDefault(platformId);
        IamUserRole userRole = new IamUserRole();
        userRole.setPlatformId(platformId);
        userRole.setUserId(user.getId());
        userRole.setRoleId(def.getId());
        iamUserRoleService.save(userRole);

        // 注册不计入登录次数；new_users 由看板实时查 iam_account 得出，无需聚合事件

        return account;
    }

    /** 定位账号（子类/spy 可覆写，便于单测绕过 baseMapper）。 */
    protected IamAccount findAccount(Long platformId, String accountName) {
        return baseMapper.selectByPlatformAndName(platformId, accountName);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resetPassword(String platformCode, String username, String mobile, String email, String newPassword) {
        Long platformId = iamPlatformService.requireIdByCode(platformCode);
        String lockKey = "iam:reset_fail:" + platformId + ":" + username;
        try {
            String cnt = redisUtil.get(lockKey);
            if (cnt != null && Integer.parseInt(cnt) >= 5) {
                throw new BusinessException("操作过于频繁，请稍后再试");
            }
        } catch (NumberFormatException ignore) {
            // 非数字视为无锁定
        }

        IamAccount account = findAccount(platformId, username);
        IamUser user = account == null ? null : iamUserService.getById(account.getUserId());
        if (user == null || !contactMatches(user, mobile, email)) {
            incrResetFail(lockKey);
            throw new BusinessException("账号信息校验失败");
        }
        if (WeakPasswordChecker.isWeak(newPassword)) {
            throw new BusinessException("密码过于简单，请更换");
        }
        account.setPassword(passwordService.encode(newPassword));
        updateById(account);
        try { redisUtil.delete("iam:login_fail:" + platformId + ":" + username); } catch (Exception ignore) { }
        try { redisUtil.delete(lockKey); } catch (Exception ignore) { }
    }

    /** 请求里给了哪个字段就比哪个，至少一个匹配；库里为 NULL 视为不匹配。 */
    private static boolean contactMatches(IamUser user, String mobile, String email) {
        String reqMobile = mobile == null ? "" : mobile.trim();
        String reqEmail = email == null ? "" : email.trim();
        if (reqMobile.isEmpty() && reqEmail.isEmpty()) {
            return false;
        }
        // 请求提供了哪个字段，哪个字段就必须匹配；未提供的字段不参与判定。
        // 这样至少一项匹配即可（保持弱校验设计），但用户同时填了错误的另一项时不会被静默忽略。
        boolean mobileOk = reqMobile.isEmpty() || reqMobile.equals(user.getMobile());
        boolean emailOk = reqEmail.isEmpty() || reqEmail.equalsIgnoreCase(user.getEmail());
        return mobileOk && emailOk;
    }

    private void incrResetFail(String lockKey) {
        try {
            Long n = redisUtil.incr(lockKey);
            if (n != null && n == 1L) {
                redisUtil.expire(lockKey, 900L);
            }
        } catch (Exception ignore) {
            // 限流服务不可用时放行判定，避免锁死
        }
    }

    @Override
    public long countNewUsers(Long platformId, LocalDate date) {
        LocalDateTime start = date.atStartOfDay();
        LocalDateTime end = date.plusDays(1).atStartOfDay();
        return lambdaQuery()
                .select(IamAccount::getUserId)
                .eq(platformId != null, IamAccount::getPlatformId, platformId)
                .ge(IamAccount::getCreateTime, start)
                .lt(IamAccount::getCreateTime, end)
                .groupBy(IamAccount::getUserId)
                .list().size();
    }

    @Override
    public Map<LocalDate, Long> countNewUsersByDate(Long platformId, LocalDate from, LocalDate to) {
        Map<LocalDate, Long> result = new TreeMap<>();
        if (from == null || to == null || to.isBefore(from)) {
            return result;
        }
        List<IamAccount> rows = lambdaQuery()
                .select(IamAccount::getUserId, IamAccount::getCreateTime)
                .eq(platformId != null, IamAccount::getPlatformId, platformId)
                .ge(IamAccount::getCreateTime, from.atStartOfDay())
                .lt(IamAccount::getCreateTime, to.plusDays(1).atStartOfDay())
                .list();
        Map<LocalDate, Set<Long>> usersByDate = new TreeMap<>();
        for (IamAccount row : rows) {
            if (row.getCreateTime() == null || row.getUserId() == null) {
                continue;
            }
            usersByDate.computeIfAbsent(row.getCreateTime().toLocalDate(), k -> new HashSet<>()).add(row.getUserId());
        }
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            result.put(d, (long) usersByDate.getOrDefault(d, Set.of()).size());
        }
        return result;
    }
}