// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.controller;

import com.baomidou.kisso.SSOHelper;
import com.baomidou.kisso.annotation.LoginIgnore;
import com.baomidou.kisso.common.Browser;
import com.baomidou.kisso.enums.TokenOrigin;
import com.baomidou.kisso.security.token.SSOToken;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import io.gitee.sandero.iam.common.dto.UserProfileDTO;
import io.gitee.sandero.iam.common.dto.request.auth.LoginReq;
import io.gitee.sandero.iam.common.dto.request.auth.RegisterReq;
import io.gitee.sandero.iam.common.dto.request.auth.ResetPasswordReq;
import io.gitee.sandero.iam.common.entity.AuthLoginLog;
import io.gitee.sandero.iam.common.entity.IamAccount;
import io.gitee.sandero.iam.common.entity.IamPlatform;
import io.gitee.sandero.iam.common.entity.IamRole;
import io.gitee.sandero.iam.common.entity.IamUser;
import io.gitee.sandero.iam.common.service.AuthClient;
import io.gitee.sandero.iam.domain.service.AuthLoginLogService;
import io.gitee.sandero.iam.domain.service.AuthSessionService;
import io.gitee.sandero.iam.domain.service.IamAccountService;
import io.gitee.sandero.iam.domain.service.IamPlatformService;
import io.gitee.sandero.iam.domain.service.IamRoleService;
import io.gitee.sandero.iam.domain.service.IamUserRoleService;
import io.gitee.sandero.iam.domain.service.IamUserService;
import io.gitee.sandero.iam.domain.service.StatAggregationService;
import io.gitee.sandero.iam.infrastructure.config.AdminAccessInterceptor;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.tools.bedrock.http.resp.R;
import org.tools.bedrock.http.resp.RR;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 认证中心（§6.3 契约改造：validateCredentials/register 走新模型）。
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController implements AuthClient {

    /**
     * 可安全回显给未认证调用者的业务提示（锁定/限流/输入校验类）。
     * 其余业务异常一律降级为通用文案，避免「该账号仅支持 SSO 登录」「账号已停用」等
     * 按账号状态分段抛出的信息被用于账号枚举。
     */
    private static final Set<String> SAFE_CLIENT_MESSAGES = Set.of(
            "登录失败次数过多，请 15 分钟后再试",
            "操作过于频繁，请稍后再试",
            "帐号或密码有误！",
            "账号信息校验失败",
            "手机号或邮箱至少填写一项",
            "密码过于简单，请更换");

    @Autowired
    protected HttpServletRequest request;

    @Autowired
    protected HttpServletResponse response;

    private final IamAccountService iamAccountService;
    private final IamUserService iamUserService;
    private final IamRoleService iamRoleService;
    private final IamUserRoleService iamUserRoleService;
    private final IamPlatformService iamPlatformService;
    private final AuthLoginLogService authLoginLogService;
    private final AuthSessionService authSessionService;
    private final StatAggregationService statAggregationService;
    private final io.gitee.sandero.iam.infrastructure.mq.AuthEventPublisher authEventPublisher;

    @Autowired
    private AdminAccessInterceptor adminAccessInterceptor;

    @Override
    @LoginIgnore
    @PostMapping("/validate-credentials")
    public R<UserProfileDTO> validateCredentials(@RequestBody @Valid LoginReq request) {
        // 说明：common 模块的 spring-boot-starter-validation 是 provided 作用域，
        // core 运行时只有 jakarta.validation-api、没有实现，Bean Validation 实际不生效。
        // 登录是最需要准确报错的入口，这里显式兜底，避免缺参数时误报"用户名或密码错误"。
        if (request.getPlatformCode() == null || request.getPlatformCode().isBlank()) {
            return R.fail("平台编码不能为空");
        }
        if (request.getAccount() == null || request.getAccount().isBlank()) {
            return R.fail("账号不能为空");
        }
        if (request.getPassword() == null || request.getPassword().isBlank()) {
            return R.fail("密码不能为空");
        }
        String platformCode = request.getPlatformCode();
        String account = request.getAccount();
        Long platformId = null;
        try {
            platformId = iamPlatformService.requireIdByCode(platformCode);
        } catch (Exception ignore) {
            // 平台码解析失败不影响登录判定，登录日志 platformId 记 null
        }
        try {
            Long userId = iamAccountService.verifyCredentialsByCode(platformCode, account, request.getPassword());
            UserProfileDTO profile = buildProfile(userId, account, platformCode);
            // kisso issuer 用作登录标识（SSO JIT/审计按账号名识别），必须传 account 而非 realName
            String jwtToken = generateToken(userId, account, TokenOrigin.HTML5);
            SSOHelper.setCookie(this.request, this.response, SSOToken.parser(jwtToken, false), true);
            profile.setToken(jwtToken);
            recordLogin(platformId, platformCode, userId, 1, 1, null);
            recordSession(platformId, userId);
            return R.ok(profile);
        } catch (Exception e) {
            log.warn("账户验证异常，用户名: {}", account, e);
            recordLogin(platformId, platformCode, null, 1, 0, e.getMessage());
            return R.fail(clientFacingMessage(e, "用户名或密码错误"));
        }
    }

    @Override
    @LoginIgnore
    @PostMapping("/register")
    public R<UserProfileDTO> register(@RequestBody @Valid RegisterReq request) {
        // 同上：Bean Validation 运行时未生效，注册入口同样显式兜底
        if (request.getPlatformCode() == null || request.getPlatformCode().isBlank()) {
            return R.fail("平台编码不能为空");
        }
        if (request.getUsername() == null || request.getUsername().isBlank()) {
            return R.fail("用户名不能为空");
        }
        if (request.getPassword() == null || request.getPassword().isBlank()) {
            return R.fail("密码不能为空");
        }
        try {
            IamAccount account = iamAccountService.register(
                    request.getPlatformCode(), request.getUsername(), request.getPassword(),
                    request.getMobile(), request.getEmail());
            UserProfileDTO profile = buildProfile(account.getUserId(), account.getAccountName(), request.getPlatformCode());
            return R.ok(profile);
        } catch (Exception e) {
            log.warn("用户注册异常，用户名: {}", request.getUsername(), e);
            return R.fail(clientFacingMessage(e, "注册失败，请稍后重试"));
        }
    }

    @Override
    @LoginIgnore
    @PostMapping("/reset-password")
    public RR resetPassword(@RequestBody @Valid ResetPasswordReq request) {
        try {
            iamAccountService.resetPassword(request.getPlatformCode(), request.getUsername(),
                    request.getMobile(), request.getEmail(), request.getNewPassword());
            return R.ok();
        } catch (Exception e) {
            log.warn("重置密码失败，用户名: {}", request.getUsername(), e);
            return R.fail(clientFacingMessage(e, "重置失败，请稍后重试"));
        }
    }

    @GetMapping("admin")
    public R<Boolean> isAdmin() {
        SSOToken ssoToken = SSOHelper.getSSOToken(request);
        if (ssoToken == null) {
            return R.fail("请先登录");
        }
        boolean admin = adminAccessInterceptor.isAdmin(ssoToken.getId(), ssoToken.getIssuer());
        return R.ok(admin);
    }

    @GetMapping("userName")
    public RR getUserName(HttpServletRequest request) {
        SSOToken ssoToken = SSOHelper.getSSOToken(request);
        return R.ok(ssoToken.getIssuer());
    }

    @LoginIgnore
    @PostMapping("/sso/callback")
    public RR ssoCallback(HttpServletRequest request, HttpServletResponse response) {
        try {
            SSOToken ssoToken = SSOHelper.getSSOToken(request);
            if (ssoToken == null) {
                return R.fail("SSO Token 不存在，请重新登录");
            }
            Long userId = Long.valueOf(ssoToken.getId());
            // SSO 回调：issuer 取 SSO 令牌中的登录名（保持与 validateCredentials 一致的语义）
            String account = ssoToken.getIssuer();
            UserProfileDTO profile = buildProfile(userId, account, null);
            SSOToken iamToken = SSOToken.parser(generateToken(userId, account, TokenOrigin.HTML5), false);
            SSOHelper.setCookie(request, response, iamToken, true);
            // SSO 回调即 AM 控制台登录：归属内置控制台平台，保证概览统计与会话可归属
            IamPlatform console = iamPlatformService.getConsolePlatform();
            Long consolePlatformId = console == null ? null : console.getId();
            String consoleCode = console == null ? null : console.getCode();
            recordLogin(consolePlatformId, consoleCode, userId, 2, 1, null);
            recordSession(consolePlatformId, userId);
            return R.ok(profile);
        } catch (Exception e) {
            log.error("SSO 登录回调异常", e);
            return R.fail("SSO 登录失败: " + e.getMessage());
        }
    }

    @LoginIgnore
    @GetMapping("/check-login")
    public RR checkLogin(HttpServletRequest request) {
        SSOToken ssoToken = SSOHelper.getSSOToken(request);
        if (ssoToken != null) {
            return R.ok(new java.util.HashMap<String, Object>() {{
                put("loggedIn", true);
                put("userId", ssoToken.getId());
                put("username", ssoToken.getIssuer());
            }});
        }
        return R.ok(new java.util.HashMap<String, Object>() {{
            put("loggedIn", false);
        }});
    }

    /**
     * 记录登录日志并聚合日统计。
     * 统计只走一条路径：优先投递 MQ 事件由消费者聚合；仅在 MQ 投递失败时同步兜底，
     * 避免同步与异步两条路径各记一次造成重复计数。
     */
    private void recordLogin(Long platformId, String platformCode, Long userId, int loginType, int result, String failReason) {
        try {
            String ip = clientIp(this.request);
            String device = safeUserAgent(this.request);
            AuthLoginLog log = new AuthLoginLog();
            // platform_id 非空：SSO 等跨平台登录记 0（全局），避免 NULL 插入失败丢失审计记录
            log.setPlatformId(platformId == null ? 0L : platformId);
            log.setPlatformCode(platformCode);
            log.setUserId(userId);
            log.setLoginType(loginType);
            log.setResult(result);
            log.setFailReason(failReason);
            log.setIp(ip);
            log.setDevice(device);
            log.setLoginTime(LocalDateTime.now());
            log.setPlatformDeleted(0);
            authLoginLogService.record(log);
            if (platformId != null) {
                boolean published = authEventPublisher.publishLogin(
                        platformId, userId, null, null, result == 1, ip, device);
                if (!published) {
                    // MQ 不可用：同步兜底，保证审计/仪表盘仍有数据
                    statAggregationService.onLogin(null, platformId, userId, result == 1, System.currentTimeMillis());
                }
            }
        } catch (Exception e) {
            log.warn("记录登录日志失败: {}", e.getMessage());
        }
    }

    /** 创建在线会话（auth_session + Redis 在线集合），失败不影响登录。 */
    private void recordSession(Long platformId, Long userId) {
        try {
            authSessionService.createOnLogin(platformId, userId,
                    java.util.UUID.randomUUID().toString(), clientIp(request), safeUserAgent(request));
        } catch (Exception e) {
            log.warn("创建在线会话失败: {}", e.getMessage());
        }
    }

    /** 未认证接口的错误文案：仅白名单内的业务提示原样返回，其余一律泛化，避免泄漏内部细节与账号枚举。 */
    private static String clientFacingMessage(Exception e, String fallback) {
        if (e instanceof org.tools.bedrock.exception.BusinessException && e.getMessage() != null
                && SAFE_CLIENT_MESSAGES.contains(e.getMessage())) {
            return e.getMessage();
        }
        return fallback;
    }

    private String clientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isEmpty()) {
            int idx = xff.indexOf(',');
            return (idx > 0 ? xff.substring(0, idx) : xff).trim();
        }
        return request.getRemoteAddr();
    }

    /** 从新模型组装 SSO 契约档案。 */
    private UserProfileDTO buildProfile(Long userId, String account, String platformCode) {
        UserProfileDTO profile = new UserProfileDTO();
        profile.setUserId(userId);
        profile.setAccount(account);
        IamUser user = iamUserService.getById(userId);
        profile.setRealName(user == null ? null : user.getRealName());
        if (platformCode != null) {
            try {
                Long platformId = iamPlatformService.requireIdByCode(platformCode);
                List<Long> roleIds = iamUserRoleService.listRoleIds(platformId, userId);
                List<IamRole> roles = iamRoleService.listByIds(roleIds);
                profile.setRoles(roles == null ? java.util.Collections.emptyList()
                        : roles.stream().map(IamRole::getCode).collect(Collectors.toList()));
            } catch (Exception e) {
                log.warn("加载角色失败 userId={}：{}", userId, e.getMessage());
            }
        }
        return profile;
    }

    protected String generateToken(Long userId, String realName, TokenOrigin tokenOrigin) {
        if (userId == null) {
            log.error("-----generateToken userId is null");
            return null;
        }
        return SSOToken.create()
                .setIp(request)
                .setUserAgent(safeUserAgent(request))
                .setId(userId)
                .setIssuer(realName)
                .setOrigin(tokenOrigin)
                .getToken();
    }

    private String safeUserAgent(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String userAgent = request.getHeader("User-Agent");
        if (userAgent == null || userAgent.trim().isEmpty()) {
            return null;
        }
        return Browser.getUserAgent(request);
    }
}
