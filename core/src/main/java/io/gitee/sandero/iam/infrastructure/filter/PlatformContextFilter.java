// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.filter;

import com.baomidou.kisso.SSOHelper;
import com.baomidou.kisso.security.token.SSOToken;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import io.gitee.sandero.iam.common.exception.PlatformAccessDeniedException;
import io.gitee.sandero.iam.domain.service.PlatformUserService;
import io.gitee.sandero.iam.infrastructure.context.PlatformContext;
import io.gitee.sandero.iam.infrastructure.context.PlatformContextHolder;
import io.gitee.sandero.iam.infrastructure.security.LoginUser;
import io.gitee.sandero.iam.infrastructure.security.SecurityUtils;
import io.gitee.sandero.iam.infrastructure.security.SuperAdminResolver;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

/**
 * 平台上下文过滤器：从 X-Platform-Id 解析平台上下文，校验访问权，写入 ThreadLocal。
 * 注意：Filter 异常不会进入 @ControllerAdvice，故在此直接写 403 JSON。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PlatformContextFilter extends OncePerRequestFilter {

    private static final Set<String> WHITE_LIST =
        Set.of("/healthz",
                "/api/v1/auth/login", "/api/v1/auth/captcha", "/api/v1/auth/refresh",
                "/api/v1/auth/register", "/api/v1/auth/validate-credentials",
                "/api/v1/auth/reset-password",
                "/api/v1/dashboard/events");

    /**
     * 需要登录态（解析 userId + 超管标记），但不要求 X-Platform-Id 的端点。
     * 典型：/api/v1/platform/accessible 查询「当前用户可访问平台列表」，本身就是跨平台查询，
     * 且前端为避免平台初始化死锁把它列入白名单（不注入 X-Platform-Id）。
     * 命中时按「全部平台视图」写入上下文（platformId=null），由各接口自行处理跨平台语义。
     */
    private static final Set<String> PLATFORM_OPTIONAL_PATHS =
        Set.of("/api/v1/platform/accessible",
                // 登录态自检端点：在平台上下文建立前调用（管理端准入校验、用户名/权限查询），
                // 只需登录态（userId/超管标记），不要求 X-Platform-Id
                "/api/v1/auth/admin",
                "/api/v1/auth/userName",
                "/api/v1/auth/permissions",
                "/api/v1/auth/check-login",
                // IAM 控制台导航固定读 IAM_CONSOLE，不依赖平台上下文（设计 §3）
                "/api/v1/menu/tree");

    private static final List<String> WHITE_PREFIXES =
        List.of("/actuator/", "/v3/api-docs", "/swagger-ui", "/static/", "/favicon.ico",
                "/api/v1/platform-auth/",
                "/api/v1/internal/",
                "/sso/"); // SSO BFF 端点（/sso/login /sso/callback /sso/me /sso/logout），
                           // 由 sso-client 控制器自身 @LoginIgnore 鉴权，平台上下文过滤器放行

    private final SuperAdminResolver superAdminResolver;
    private final PlatformUserService platformUserService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        try {
            String path = request.getServletPath();
            if (WHITE_LIST.contains(path)
                    || WHITE_PREFIXES.stream().anyMatch(path::startsWith)) {
                chain.doFilter(request, response);
                return;
            }

            SSOToken token;
            try {
                token = SSOHelper.getSSOToken(request);
            } catch (Exception e) {
                token = null;
            }
            if (token == null) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                return;
            }

            Long userId;
            try {
                userId = Long.valueOf(token.getId());
            } catch (Exception e) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                return;
            }
            boolean superAdmin = superAdminResolver.isSuperAdmin(userId, token.getIssuer());
            SecurityUtils.set(new LoginUser(userId, token.getIssuer(), superAdmin));

            // 无需平台上下文的端点：按「全部平台视图」写入（platformId=null），不要求 X-Platform-Id
            if (PLATFORM_OPTIONAL_PATHS.contains(path)) {
                PlatformContextHolder.set(new PlatformContext(userId, null, superAdmin));
                chain.doFilter(request, response);
                return;
            }

            String header = request.getHeader("X-Platform-Id");
            log.debug("X-Platform-Id raw header value: [{}]", header);
            // 「全部平台」聚合视图已下线：所有业务请求必须落在具体平台（默认 IAM 控制台）。
            // 显式拒绝比静默降级更安全——避免前端仍带 ALL 时读到空数据或跨平台写。
            if ("ALL".equalsIgnoreCase(header)) {
                throw new PlatformAccessDeniedException("已不再支持「全部平台」视图，请指定具体平台");
            }
            if (header == null || header.isBlank()) {
                throw new PlatformAccessDeniedException("缺少 X-Platform-Id 请求头");
            }
            Long pid;
            try {
                pid = Long.parseLong(header.trim());
            } catch (NumberFormatException e) {
                throw new PlatformAccessDeniedException("X-Platform-Id 非法: " + header);
            }
            if (!superAdmin) {
                platformUserService.checkAccess(userId, pid);
            }
            PlatformContextHolder.set(new PlatformContext(userId, pid, superAdmin));
            chain.doFilter(request, response);
        } catch (PlatformAccessDeniedException e) {
            writePlatformDenied(response, e.getMessage());
        } finally {
            PlatformContextHolder.clear();
            SecurityUtils.clear();
        }
    }

    private void writePlatformDenied(HttpServletResponse response, String message) throws IOException {
        log.warn("平台访问拒绝:{}", message);
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        String json = "{\"code\":\"PLATFORM_ACCESS_DENIED\",\"msg\":\"" + escape(message) + "\"}";
        response.getWriter().write(json);
        response.getWriter().flush();
    }

    private String escape(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
