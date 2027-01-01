// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service.impl;

import io.gitee.sandero.iam.common.entity.IamAccount;
import io.gitee.sandero.iam.common.entity.IamRole;
import io.gitee.sandero.iam.common.entity.IamUser;
import io.gitee.sandero.iam.domain.service.IamPlatformService;
import io.gitee.sandero.iam.domain.service.IamRoleService;
import io.gitee.sandero.iam.domain.service.IamUserRoleService;
import io.gitee.sandero.iam.domain.service.IamUserService;
import io.gitee.sandero.iam.infrastructure.repository.IamPlatformUserMapper;
import io.gitee.sandero.iam.infrastructure.security.PasswordService;
import io.gitee.sandero.iam.infrastructure.util.RedisUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.tools.bedrock.exception.BusinessException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class IamAccountServiceImplTest {

    private IamAccountServiceImpl service;
    private IamUserService iamUserService;
    private IamPlatformService iamPlatformService;
    private IamRoleService iamRoleService;
    private IamUserRoleService iamUserRoleService;
    private IamPlatformUserMapper platformUserMapper;
    private PasswordService passwordService;
    private RedisUtil redisUtil;

    @BeforeEach
    void setUp() {
        iamUserService = mock(IamUserService.class);
        iamPlatformService = mock(IamPlatformService.class);
        iamRoleService = mock(IamRoleService.class);
        iamUserRoleService = mock(IamUserRoleService.class);
        platformUserMapper = mock(IamPlatformUserMapper.class);
        passwordService = mock(PasswordService.class);
        redisUtil = mock(RedisUtil.class);
        service = new IamAccountServiceImpl(
                passwordService, redisUtil, iamPlatformService, iamUserService,
                iamRoleService, iamUserRoleService, platformUserMapper);
    }

    @Test
    void registerWritesMobileAndEmailIntoIamUser() {
        when(iamPlatformService.requireIdByCode("IAM_CONSOLE")).thenReturn(1L);
        when(passwordService.encode("Abcd1234")).thenReturn("$2a$10$hash");
        when(iamRoleService.requireDefault(1L)).thenReturn(roleOf(2L));
        when(iamUserService.save(any(IamUser.class))).thenAnswer(inv -> {
            IamUser u = inv.getArgument(0);
            u.setId(99L);
            return true;
        });

        IamAccountServiceImpl spyService = spy(service);
        doReturn(true).when(spyService).save(any(IamAccount.class));

        IamAccount account = spyService.register(
                "IAM_CONSOLE", "tester01", "Abcd1234", "13800138000", "t@example.com");

        ArgumentCaptor<IamUser> captor = ArgumentCaptor.forClass(IamUser.class);
        verify(iamUserService).save(captor.capture());
        IamUser saved = captor.getValue();
        assertEquals("13800138000", saved.getMobile());
        assertEquals("t@example.com", saved.getEmail());
        assertEquals(99L, account.getUserId());
    }

    @Test
    void registerRejectsWhenBothContactEmpty() {
        when(iamPlatformService.requireIdByCode("IAM_CONSOLE")).thenReturn(1L);
        assertThrows(BusinessException.class,
                () -> service.register("IAM_CONSOLE", "tester01", "Abcd1234", "", ""));
    }

    @Test
    void registerRejectsWeakPassword() {
        when(iamPlatformService.requireIdByCode("IAM_CONSOLE")).thenReturn(1L);
        when(iamUserService.save(any(IamUser.class))).thenReturn(true);
        assertThrows(BusinessException.class,
                () -> service.register("IAM_CONSOLE", "tester01", "12345678", "13800138000", ""));
    }

    @Test
    void resetPasswordSucceedsWhenMobileMatches() {
        IamAccountServiceImpl spy = spy(service);
        IamAccount account = accountOf(10L, 99L, "$2a$10$old");
        doReturn(account).when(spy).findAccount(1L, "tester01");
        when(iamPlatformService.requireIdByCode("IAM_CONSOLE")).thenReturn(1L);
        when(iamUserService.getById(99L)).thenReturn(userOf(99L, "13800138000", null));
        when(passwordService.encode("Newpass123")).thenReturn("$2a$10$new");
        doReturn(true).when(spy).updateById(any(IamAccount.class));

        spy.resetPassword("IAM_CONSOLE", "tester01", "13800138000", "", "Newpass123");

        assertEquals("$2a$10$new", account.getPassword());
        verify(redisUtil).delete("iam:login_fail:1:tester01");
    }

    @Test
    void resetPasswordSucceedsWhenEmailMatches() {
        IamAccountServiceImpl spy = spy(service);
        IamAccount account = accountOf(10L, 99L, "$2a$10$old");
        doReturn(account).when(spy).findAccount(1L, "tester01");
        when(iamPlatformService.requireIdByCode("IAM_CONSOLE")).thenReturn(1L);
        when(iamUserService.getById(99L)).thenReturn(userOf(99L, null, "t@example.com"));
        when(passwordService.encode("Newpass123")).thenReturn("$2a$10$new");
        doReturn(true).when(spy).updateById(any(IamAccount.class));

        spy.resetPassword("IAM_CONSOLE", "tester01", "", "T@Example.com", "Newpass123");

        assertEquals("$2a$10$new", account.getPassword());
    }

    @Test
    void resetPasswordRejectsWhenContactMismatch() {
        IamAccountServiceImpl spy = spy(service);
        doReturn(accountOf(10L, 99L, "$2a$10$old")).when(spy).findAccount(1L, "tester01");
        when(iamPlatformService.requireIdByCode("IAM_CONSOLE")).thenReturn(1L);
        when(iamUserService.getById(99L)).thenReturn(userOf(99L, "13800138000", null));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> spy.resetPassword("IAM_CONSOLE", "tester01", "13900139000", "", "Newpass123"));
        assertEquals("账号信息校验失败", ex.getMessage());
    }

    @Test
    void resetPasswordRejectsNullStoredContact() {
        IamAccountServiceImpl spy = spy(service);
        doReturn(accountOf(10L, 99L, "$2a$10$old")).when(spy).findAccount(1L, "tester01");
        when(iamPlatformService.requireIdByCode("IAM_CONSOLE")).thenReturn(1L);
        when(iamUserService.getById(99L)).thenReturn(userOf(99L, null, null));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> spy.resetPassword("IAM_CONSOLE", "tester01", "13800138000", "", "Newpass123"));
        assertEquals("账号信息校验失败", ex.getMessage());
    }

    @Test
    void resetPasswordRejectsUnknownAccount() {
        IamAccountServiceImpl spy = spy(service);
        doReturn(null).when(spy).findAccount(1L, "ghost");
        when(iamPlatformService.requireIdByCode("IAM_CONSOLE")).thenReturn(1L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> spy.resetPassword("IAM_CONSOLE", "ghost", "13800138000", "", "Newpass123"));
        assertEquals("账号信息校验失败", ex.getMessage());
    }

    @Test
    void resetPasswordRejectsWeakNewPassword() {
        IamAccountServiceImpl spy = spy(service);
        doReturn(accountOf(10L, 99L, "$2a$10$old")).when(spy).findAccount(1L, "tester01");
        when(iamPlatformService.requireIdByCode("IAM_CONSOLE")).thenReturn(1L);
        when(iamUserService.getById(99L)).thenReturn(userOf(99L, "13800138000", null));

        assertThrows(BusinessException.class,
                () -> spy.resetPassword("IAM_CONSOLE", "tester01", "13800138000", "", "12345678"));
    }

    @Test
    void resetPasswordRateLimited() {
        IamAccountServiceImpl spy = spy(service);
        when(redisUtil.get("iam:reset_fail:1:tester01")).thenReturn("5");
        when(iamPlatformService.requireIdByCode("IAM_CONSOLE")).thenReturn(1L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> spy.resetPassword("IAM_CONSOLE", "tester01", "13800138000", "", "Newpass123"));
        assertTrue(ex.getMessage().contains("过于频繁"));
    }

    private static IamAccount accountOf(Long id, Long userId, String password) {
        IamAccount a = new IamAccount();
        a.setId(id);
        a.setUserId(userId);
        a.setPassword(password);
        a.setPlatformId(1L);
        a.setAccountName("tester01");
        return a;
    }

    private static IamUser userOf(Long id, String mobile, String email) {
        IamUser u = new IamUser();
        u.setId(id);
        u.setMobile(mobile);
        u.setEmail(email);
        return u;
    }

    private static IamRole roleOf(Long id) {
        IamRole r = new IamRole();
        r.setId(id);
        return r;
    }
}
