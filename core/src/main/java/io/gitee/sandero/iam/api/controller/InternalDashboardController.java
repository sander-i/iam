// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.controller;

import com.baomidou.kisso.annotation.LoginIgnore;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import io.gitee.sandero.iam.common.dto.SessionIntervalDTO;
import io.gitee.sandero.iam.common.entity.AuthSession;
import io.gitee.sandero.iam.common.entity.StatPlatformDaily;
import io.gitee.sandero.iam.domain.service.AuthLoginLogService;
import io.gitee.sandero.iam.domain.service.AuthSessionService;
import io.gitee.sandero.iam.common.entity.IamPlatform;
import io.gitee.sandero.iam.domain.service.IamAccountService;
import io.gitee.sandero.iam.domain.service.IamPlatformService;
import io.gitee.sandero.iam.domain.service.StatPlatformDailyService;
import io.gitee.sandero.iam.infrastructure.util.NavEntryResolver;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.tools.bedrock.http.resp.R;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 内部运营 Dashboard 接口（供 sso-ui 首页经 X-Internal-Token 调用，无 AM 登录态）。
 * 数据口径为全平台：活跃用户/在线用户/登录趋势实时读取 auth_session、auth_login_log 并去重。
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/internal/dashboard")
@RequiredArgsConstructor
public class InternalDashboardController {

    private final AuthSessionService authSessionService;
    private final AuthLoginLogService authLoginLogService;
    private final IamAccountService iamAccountService;
    private final StatPlatformDailyService statPlatformDailyService;
    private final IamPlatformService iamPlatformService;
    private final io.gitee.sandero.iam.domain.service.IamPlatformClientService iamPlatformClientService;

    @Value("${iam.dashboard.internal-token:change-me-internal-token}")
    private String internalToken;

    /**
     * 平台导航允许跳转的域名后缀（逗号分隔）。空 = 不过滤，保持改造前行为。
     */
    @Value("${iam.dashboard.nav.allowed-domains:}")
    private String navAllowedDomains = "";

    /** 统计日业务时区，须与 StatAggregationService 写入侧保持一致，避免按 JVM 默认时区取“今天”导致查空。 */
    @Value("${iam.stats.zone:Asia/Shanghai}")
    private String statsZoneId = "Asia/Shanghai";

    @Autowired
    private HttpServletRequest request;

    private R<?> checkInternalToken() {
        String token = request.getHeader("X-Internal-Token");
        if (token == null || !token.equals(internalToken)) {
            log.warn("内部 Dashboard 接口令牌校验失败");
            return R.fail("无权访问");
        }
        return null;
    }

    @LoginIgnore
    @GetMapping("/overview")
    public R<LinkedHashMap<String, Object>> overview() {
        R<?> denied = checkInternalToken();
        if (denied != null) {
            return R.fail("无权访问");
        }
        LocalDate today = LocalDate.now(ZoneId.of(statsZoneId));
        StatPlatformDaily daily = statPlatformDailyService.getGlobalByDate(today);
        long[] sf = authLoginLogService.countSuccessFail(null,
                today.atStartOfDay(), today.plusDays(1).atStartOfDay());
        int livePeak = authSessionService.onlinePeak(null, today);
        int storedPeak = daily == null || daily.getOnlinePeak() == null ? 0 : daily.getOnlinePeak();
        BigDecimal avgSessionSeconds = authSessionService.avgSessionSeconds(null, today);
        if (avgSessionSeconds == null) {
            avgSessionSeconds = daily == null || daily.getAvgSessionSeconds() == null
                    ? BigDecimal.ZERO : daily.getAvgSessionSeconds();
        }

        LinkedHashMap<String, Object> data = new LinkedHashMap<>();
        data.put("activeUsers", authSessionService.countActiveUsers(null, today));
        data.put("newUsers", iamAccountService.countNewUsers(null, today));
        data.put("loginCount", sf[0]);
        data.put("loginFailCount", sf[1]);
        data.put("onlineUsers", authSessionService.countOnlineUsers(null));
        data.put("onlinePeak", Math.max(livePeak, storedPeak));
        data.put("avgSessionSeconds", avgSessionSeconds);
        return R.ok(data);
    }

    @LoginIgnore
    @GetMapping("/online")
    public R<ArrayList<AuthSession>> online() {
        R<?> denied = checkInternalToken();
        if (denied != null) {
            return R.fail("无权访问");
        }
        // 续期只针对当前请求者自己的会话：userId 取自 SSO token，而不是客户端传入的
        // query 参数。内部 token 会随前端 bundle 一起下发，若按 query 参数续期，
        // 任何拿到该 token 的人都能无限续期任意用户的会话。
        Long selfId = currentSsoUserId();
        if (selfId != null) {
            try {
                authSessionService.touchByUser(selfId);
            } catch (Exception ignored) {
                // 续期失败不影响查询
            }
        }
        return R.ok(new ArrayList<>(authSessionService.listOnlineAll()));
    }

    /** 从 SSO cookie 解析当前请求者 userId；无有效会话时返回 null（不续期）。 */
    private Long currentSsoUserId() {
        try {
            com.baomidou.kisso.security.token.SSOToken token =
                    com.baomidou.kisso.SSOHelper.getSSOToken(request);
            if (token == null || token.getId() == null) {
                return null;
            }
            return Long.valueOf(token.getId());
        } catch (Exception e) {
            return null;
        }
    }

    @LoginIgnore
    @GetMapping("/login-trend")
    public R<ArrayList<LinkedHashMap<String, Object>>> loginTrend(@RequestParam(required = false) String from,
                                                   @RequestParam(required = false) String to) {
        R<?> denied = checkInternalToken();
        if (denied != null) {
            return R.fail("无权访问");
        }
        LocalDate[] range = parseRange(from, to);
        Map<LocalDate, long[]> daily = authLoginLogService.countDaily(null, range[0], range[1]);
        ArrayList<LinkedHashMap<String, Object>> rows = new ArrayList<>();
        for (Map.Entry<LocalDate, long[]> e : daily.entrySet()) {
            long success = e.getValue()[0];
            long fail = e.getValue()[1];
            long total = success + fail;
            LinkedHashMap<String, Object> m = new LinkedHashMap<>();
            m.put("date", e.getKey());
            m.put("loginCount", success);
            m.put("loginFailCount", fail);
            m.put("loginFailRate", total == 0 ? BigDecimal.ZERO
                    : BigDecimal.valueOf(fail * 100L).divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP));
            rows.add(m);
        }
        return R.ok(rows);
    }

    @LoginIgnore
    @GetMapping("/user-growth")
    public R<ArrayList<LinkedHashMap<String, Object>>> userGrowth(@RequestParam(required = false) String from,
                                                   @RequestParam(required = false) String to) {
        R<?> denied = checkInternalToken();
        if (denied != null) {
            return R.fail("无权访问");
        }
        LocalDate[] range = parseRange(from, to);
        Map<LocalDate, Long> active = authSessionService.queryActiveUsersByDate(null, range[0], range[1]);
        Map<LocalDate, Long> newUsers = iamAccountService.countNewUsersByDate(null, range[0], range[1]);
        ArrayList<LinkedHashMap<String, Object>> rows = new ArrayList<>();
        for (Map.Entry<LocalDate, Long> e : active.entrySet()) {
            LinkedHashMap<String, Object> m = new LinkedHashMap<>();
            m.put("date", e.getKey());
            m.put("newUsers", newUsers.getOrDefault(e.getKey(), 0L));
            m.put("activeUsers", e.getValue());
            rows.add(m);
        }
        return R.ok(rows);
    }

    @LoginIgnore
    @GetMapping("/session-duration")
    public R<ArrayList<LinkedHashMap<String, Object>>> sessionDuration(@RequestParam(required = false) String from,
                                                        @RequestParam(required = false) String to) {
        R<?> denied = checkInternalToken();
        if (denied != null) {
            return R.fail("无权访问");
        }
        LocalDate[] range = parseRange(from, to);
        Map<LocalDate, long[]> daily = authSessionService.querySessionDurationByDate(null, range[0], range[1]);
        ArrayList<LinkedHashMap<String, Object>> rows = new ArrayList<>();
        for (Map.Entry<LocalDate, long[]> e : daily.entrySet()) {
            long sessionCount = e.getValue()[0];
            long totalSeconds = e.getValue()[1];
            LinkedHashMap<String, Object> m = new LinkedHashMap<>();
            m.put("date", e.getKey());
            m.put("sessionCount", sessionCount);
            m.put("avgSessionSeconds", sessionCount == 0 ? BigDecimal.ZERO
                    : BigDecimal.valueOf(totalSeconds).divide(BigDecimal.valueOf(sessionCount), 2, RoundingMode.HALF_UP));
            m.put("totalSessionSeconds", totalSeconds);
            rows.add(m);
        }
        return R.ok(rows);
    }

    /**
     * 指定日期的会话区间（甘特图数据源）：跨平台，按起始时间排序返回。
     */
    @LoginIgnore
    @GetMapping("/session-intervals")
    public R<ArrayList<SessionIntervalDTO>> sessionIntervals(@RequestParam(required = false) String date) {
        R<?> denied = checkInternalToken();
        if (denied != null) {
            return R.fail("无权访问");
        }
        LocalDate day = date == null || date.isEmpty() ? LocalDate.now(ZoneId.of(statsZoneId)) : LocalDate.parse(date);
        LocalDateTime dayStart = day.atStartOfDay();
        LocalDateTime dayEnd = day.plusDays(1).atStartOfDay().minusNanos(1);

        ArrayList<SessionIntervalDTO> rows = new ArrayList<>();
        for (AuthSession s : authSessionService.listActiveByDate(day)) {
            SessionIntervalDTO dto = new SessionIntervalDTO();
            dto.setUserId(s.getUserId());
            dto.setSessionId(s.getSessionId());
            dto.setDevice(s.getDevice());
            dto.setIp(s.getIp());

            LocalDateTime start = s.getLoginTime();
            if (start == null || start.isBefore(dayStart)) {
                start = dayStart;
            }
            LocalDateTime end;
            String status;
            if (s.getLogoutTime() != null) {
                end = s.getLogoutTime();
                status = "logout";
            } else if (Integer.valueOf(1).equals(s.getStatus())) {
                end = LocalDateTime.now();
                status = "active";
            } else {
                end = s.getLastActiveTime() != null ? s.getLastActiveTime() : s.getExpireTime();
                status = "expired";
            }
            if (end == null || end.isAfter(dayEnd)) {
                end = dayEnd;
            }
            if (end.isBefore(start)) {
                end = start;
            }
            dto.setStart(start);
            dto.setEnd(end);
            dto.setStatus(status);
            rows.add(dto);
        }
        rows.sort(Comparator.comparing(SessionIntervalDTO::getStart));
        return R.ok(rows);
    }

    /**
     * 平台导航：当前用户可访问的平台 + 各平台登录入口。
     * <p>入口取平台自身 sso-client 的登录端点（由注册的回调地址推导），
     * 不能直接拼 /oauth/authorize：该端点要求 redirect_uri，公共客户端还强制 PKCE，
     * 且绕过 sso-client 会导致 state/nonce 缺失、回调校验失败。</p>
     */
    @LoginIgnore
    @GetMapping("/nav")
    public R<ArrayList<LinkedHashMap<String, Object>>> nav(@RequestParam("userId") Long userId) {
        R<?> denied = checkInternalToken();
        if (denied != null) {
            return R.fail("无权访问");
        }
        ArrayList<LinkedHashMap<String, Object>> result = new ArrayList<>();
        for (IamPlatform p : iamPlatformService.listAccessible(userId)) {
            if (!Integer.valueOf(1).equals(p.getStatus())) {
                continue;
            }
            LinkedHashMap<String, Object> item = new LinkedHashMap<>();
            item.put("id", p.getId());
            item.put("name", p.getName());
            item.put("code", p.getCode());
            // 取该平台第一个可用 client（web-bff > web-spa > 其他），并由回调地址推导登录入口
            java.util.Optional<io.gitee.sandero.iam.common.entity.IamPlatformClient> picked =
                    iamPlatformClientService.lambdaQuery()
                            .eq(io.gitee.sandero.iam.common.entity.IamPlatformClient::getPlatformId, p.getId())
                            .eq(io.gitee.sandero.iam.common.entity.IamPlatformClient::getStatus, 1)
                            .list().stream()
                            .filter(c -> c.getClientId() != null)
                            .sorted(java.util.Comparator.comparingInt(
                                    c -> clientTypeRank(c.getClientType())))
                            .findFirst();
            if (picked.isPresent()) {
                io.gitee.sandero.iam.common.entity.IamPlatformClient c = picked.get();
                item.put("clientId", c.getClientId());
                List<String> allowedDomains = navAllowedDomainList();
                String requestHost = resolveRequestHost();
                List<String> redirectUris = NavEntryResolver.parseRedirectUris(c.getRedirectUris());
                String selected = NavEntryResolver.selectRedirectUri(redirectUris, requestHost, allowedDomains);
                String entry = NavEntryResolver.deriveLoginEntry(selected);
                if (entry != null) {
                    boolean crossDomain = !NavEntryResolver.sameDomain(
                            NavEntryResolver.normalizeHost(entryHost(entry)), requestHost, allowedDomains);
                    item.put("crossDomain", crossDomain);
                    // 过滤开启且跨域时不返回 entryUrl，前端显示「未接入」；
                    // Host 解析不出来（无 Host / 无 XFH）时不做过滤，避免把全部平台误判为跨域
                    if (allowedDomains.isEmpty() || requestHost == null || !crossDomain) {
                        item.put("entryUrl", entry);
                    }
                }
            }
            result.add(item);
        }
        return R.ok(result);
    }

    /** web-bff 优先（服务端换码，无需 PKCE），其次 web-spa，其余靠后 */
    private static int clientTypeRank(String clientType) {
        if ("web-bff".equals(clientType)) {
            return 0;
        }
        if ("web-spa".equals(clientType)) {
            return 1;
        }
        return 2;
    }

    private List<String> navAllowedDomainList() {
        if (navAllowedDomains == null || navAllowedDomains.trim().isEmpty()) {
            return java.util.Collections.emptyList();
        }
        List<String> result = new ArrayList<>();
        for (String part : navAllowedDomains.split(",")) {
            String value = part.trim();
            if (!value.isEmpty()) {
                result.add(value);
            }
        }
        return result;
    }

    /**
     * 当前请求的主机名：优先 X-Forwarded-Host（nginx 反代），其次 Host 头。
     */
    private String resolveRequestHost() {
        String forwarded = request.getHeader("X-Forwarded-Host");
        String raw = forwarded != null && !forwarded.trim().isEmpty()
                ? forwarded : request.getHeader("Host");
        if (raw == null || raw.trim().isEmpty()) {
            raw = request.getServerName();
        }
        return NavEntryResolver.normalizeHost(raw);
    }

    private static String entryHost(String entryUrl) {
        try {
            return java.net.URI.create(entryUrl).getHost();
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private LocalDate[] parseRange(String from, String to) {
        LocalDate now = LocalDate.now(ZoneId.of(statsZoneId));
        LocalDate f = from == null || from.isEmpty() ? now.minusDays(30) : LocalDate.parse(from);
        LocalDate t = to == null || to.isEmpty() ? now : LocalDate.parse(to);
        return new LocalDate[]{f, t};
    }
}