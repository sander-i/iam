// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.config;

import com.baomidou.kisso.SSOHelper;
import com.baomidou.kisso.annotation.LoginIgnore;
import com.baomidou.kisso.security.token.SSOToken;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import io.gitee.sandero.iam.common.entity.IamAccount;
import io.gitee.sandero.iam.infrastructure.repository.IamAccountMapper;
import io.gitee.sandero.iam.infrastructure.repository.IamRoleMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.tools.bedrock.http.resp.R;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 管理端访问拦截：非管理账号直接拒绝访问 iam-ui 所依赖的管理接口。
 * 判定：拥有 IAM_CONSOLE 平台内的管理角色（iam.admin.role-codes），或账号名命中 iam.admin.accounts
 * 白名单且该白名单账号在 IAM_CONSOLE 平台内确属当前用户。
 */
@Slf4j
@Component
public class AdminAccessInterceptor implements HandlerInterceptor {

    public static final String DENIED_HEADER = "X-Am-Denied";
    public static final String DENIED_VALUE = "non-admin";
    private static final long CONSOLE_PLATFORM_ID = 1L;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Value("${iam.admin.enabled:true}")
    private boolean enabled;

    @Value("${iam.admin.accounts:admin}")
    private String adminAccounts;

    @Value("${iam.admin.role-codes:SUPER_ADMIN}")
    private String adminRoleCodes;

    @Autowired(required = false)
    private IamRoleMapper iamRoleMapper;

    @Autowired(required = false)
    private IamAccountMapper iamAccountMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (!enabled || "OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        if (!(handler instanceof HandlerMethod)) {
            return true;
        }
        HandlerMethod method = (HandlerMethod) handler;
        if (method.hasMethodAnnotation(LoginIgnore.class) || method.getBeanType().isAnnotationPresent(LoginIgnore.class)) {
            return true;
        }
        if (isAdminCheckPath(request)) {
            return true;
        }
        SSOToken token;
        try {
            token = SSOHelper.getSSOToken(request);
        } catch (Exception e) {
            token = null;
        }
        if (Objects.isNull(token)) {
            writeDenied(response, HttpServletResponse.SC_UNAUTHORIZED, "未登录", null);
            return false;
        }
        // 白名单账号名只在「控制台平台内确属该用户的同名账号」时生效，防止其它平台自注册同名账号提权
        if (isAdmin(token.getId(), token.getIssuer())) {
            return true;
        }
        log.warn("非管理账号访问管理端被拒绝：{} {}", token.getIssuer(), request.getRequestURI());
        writeDenied(response, HttpServletResponse.SC_FORBIDDEN, "非管理账号无权访问，请联系管理员", DENIED_VALUE);
        return false;
    }

    /**
     * 管理端准入的统一判定，/api/v1/auth/admin 与本拦截器共用，避免两处结论不一致。
     */
    public boolean isAdmin(String userId, String account) {
        return hasAdminRole(userId) || (isAdminAccount(account) && isConsoleAccount(userId, account));
    }

    /**
     * 账号白名单只能作为「辅助」判据，不能单独成立：account_name 仅在平台内唯一，
     * 任何人在自建平台注册同名账号都会命中白名单从而获得控制台权限。
     * 因此白名单命中后仍须确认该账号是 IAM_CONSOLE 平台内归属当前用户的有效账号。
     */
    public boolean isAdminAccount(String account) {
        return account != null && !account.isEmpty() && split(adminAccounts).contains(account);
    }

    /** 当前用户在 IAM_CONSOLE 平台内是否存在 account_name 匹配且有效的同名账号。 */
    private boolean isConsoleAccount(String userId, String account) {
        if (iamAccountMapper == null) {
            return false;
        }
        Long uid;
        try {
            uid = Long.valueOf(userId);
        } catch (Exception e) {
            return false;
        }
        try {
            IamAccount acc = iamAccountMapper.selectByPlatformAndName(CONSOLE_PLATFORM_ID, account);
            return acc != null
                    && uid.equals(acc.getUserId())
                    && Integer.valueOf(1).equals(acc.getStatus());
        } catch (Exception e) {
            log.warn("校验控制台白名单账号失败 userId={}：{}", userId, e.getMessage());
            return false;
        }
    }

    /**
     * 角色判定必须绕过租户拦截器：管理角色属于 IAM_CONSOLE（platform_id=1）。
     * 若走普通 service 查询，会因当前请求的 platform_id（如自建平台）被追加
     * platform_id = 当前平台，导致永远查不到 SUPER_ADMIN → 超管在自建平台被判非管理员。
     */
    public boolean hasAdminRole(String userId) {
        if (iamRoleMapper == null) {
            return false;
        }
        Long uid;
        try {
            uid = Long.valueOf(userId);
        } catch (Exception e) {
            return false;
        }
        Set<String> codes = split(adminRoleCodes);
        if (codes.isEmpty()) {
            return false;
        }
        try {
            List<String> roleCodes = iamRoleMapper.selectRoleCodesByUserAndPlatform(uid, CONSOLE_PLATFORM_ID);
            return roleCodes != null && roleCodes.stream().anyMatch(codes::contains);
        } catch (Exception e) {
            log.warn("校验管理员角色失败：{}", e.getMessage());
            return false;
        }
    }

    private boolean isAdminCheckPath(HttpServletRequest request) {
        String uri = request.getRequestURI();
        return uri != null && uri.endsWith("/api/v1/auth/admin");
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

    private void writeDenied(HttpServletResponse response, int status, String message, String deniedHeader) throws Exception {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        if (deniedHeader != null) {
            response.setHeader(DENIED_HEADER, deniedHeader);
        }
        response.getWriter().write(MAPPER.writeValueAsString(R.fail(message)));
        response.getWriter().flush();
    }
}
