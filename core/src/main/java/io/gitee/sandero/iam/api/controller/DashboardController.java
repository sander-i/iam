// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.controller;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import io.gitee.sandero.iam.common.entity.AuthSession;
import io.gitee.sandero.iam.common.entity.StatPlatformDaily;
import io.gitee.sandero.iam.domain.service.AuthLoginLogService;
import io.gitee.sandero.iam.domain.service.AuthSessionService;
import io.gitee.sandero.iam.domain.service.IamAccountService;
import io.gitee.sandero.iam.domain.service.StatPlatformDailyService;
import io.gitee.sandero.iam.infrastructure.context.PlatformContextHolder;
import io.gitee.sandero.iam.infrastructure.permission.RequiresPermission;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.tools.bedrock.http.resp.R;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 运营 Dashboard 接口（§9.6）。
 * 活跃用户/在线用户/登录趋势直接读取 auth_session、auth_login_log 实时去重统计，
 * 不依赖 MQ 聚合的 stat_platform_daily（该表仅作周期汇总与归档）。
 * platformId=null 表示 ALL 视图（跨平台，不加平台过滤）。
 */
@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final AuthSessionService authSessionService;
    private final AuthLoginLogService authLoginLogService;
    private final IamAccountService iamAccountService;
    private final StatPlatformDailyService statPlatformDailyService;

    @Value("${iam.dashboard.internal-token:change-me-internal-token}")
    private String internalToken;

    /** 统计日业务时区，须与 StatAggregationService 写入侧保持一致，避免按 JVM 默认时区取“今天”导致查空。 */
    @Value("${iam.stats.zone:Asia/Shanghai}")
    private String statsZoneId = "Asia/Shanghai";

    /** 「全部平台」视图已下线：看板恒按当前平台统计 */
    private Long resolvePlatformId() {
        return PlatformContextHolder.platformId();
    }

    @GetMapping("/overview")
    @RequiresPermission("dashboard:overview")
    public R<LinkedHashMap<String, Object>> overview() {
        Long pid = resolvePlatformId();
        LocalDate today = LocalDate.now(ZoneId.of(statsZoneId));
        StatPlatformDaily daily = pid == null
                ? statPlatformDailyService.getGlobalByDate(today)
                : statPlatformDailyService.getByDate(pid, today);

        long[] sf = authLoginLogService.countSuccessFail(pid,
                today.atStartOfDay(), today.plusDays(1).atStartOfDay());
        long online = authSessionService.countOnlineUsers(pid);
        long activeUsers = authSessionService.countActiveUsers(pid, today);
        long newUsers = iamAccountService.countNewUsers(pid, today);
        int livePeak = authSessionService.onlinePeak(pid, today);
        int storedPeak = daily == null || daily.getOnlinePeak() == null ? 0 : daily.getOnlinePeak();
        BigDecimal avgSessionSeconds = authSessionService.avgSessionSeconds(pid, today);
        if (avgSessionSeconds == null) {
            avgSessionSeconds = daily == null || daily.getAvgSessionSeconds() == null
                    ? BigDecimal.ZERO : daily.getAvgSessionSeconds();
        }

        LinkedHashMap<String, Object> data = new LinkedHashMap<>();
        data.put("activeUsers", activeUsers);
        data.put("newUsers", newUsers);
        data.put("loginCount", sf[0]);
        data.put("loginFailCount", sf[1]);
        data.put("onlineUsers", online);
        data.put("onlinePeak", Math.max(livePeak, storedPeak));
        data.put("avgSessionSeconds", avgSessionSeconds);
        return R.ok(data);
    }

    @GetMapping("/online")
    @RequiresPermission("dashboard:online")
    public R<ArrayList<AuthSession>> online() {
        Long pid = resolvePlatformId();
        return R.ok(new ArrayList<>(pid == null ? authSessionService.listOnlineAll() : authSessionService.listOnline(pid)));
    }

    @GetMapping("/login-trend")
    @RequiresPermission("dashboard:login-trend")
    public R<ArrayList<LinkedHashMap<String, Object>>> loginTrend(@RequestParam(required = false) String from,
                                                   @RequestParam(required = false) String to) {
        LocalDate[] range = parseRange(from, to);
        Long pid = resolvePlatformId();
        Map<LocalDate, long[]> daily = authLoginLogService.countDaily(pid, range[0], range[1]);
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

    @GetMapping("/user-growth")
    @RequiresPermission("dashboard:user-growth")
    public R<ArrayList<LinkedHashMap<String, Object>>> userGrowth(@RequestParam(required = false) String from,
                                                   @RequestParam(required = false) String to) {
        LocalDate[] range = parseRange(from, to);
        Long pid = resolvePlatformId();
        Map<LocalDate, Long> active = authSessionService.queryActiveUsersByDate(pid, range[0], range[1]);
        Map<LocalDate, Long> newUsers = iamAccountService.countNewUsersByDate(pid, range[0], range[1]);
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

    @GetMapping("/session-duration")
    @RequiresPermission("dashboard:session-duration")
    public R<ArrayList<LinkedHashMap<String, Object>>> sessionDuration(@RequestParam(required = false) String from,
                                                        @RequestParam(required = false) String to) {
        LocalDate[] range = parseRange(from, to);
        Long pid = resolvePlatformId();
        Map<LocalDate, long[]> daily = authSessionService.querySessionDurationByDate(pid, range[0], range[1]);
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
     * 事件上报（内部接口，X-Internal-Token + body.platformId 校验）。TODO: MQ 生产 + stat_event_dedup 去重。
     */
    @PostMapping("/events")
    public R<Boolean> events(HttpServletRequest request) {
        String token = request.getHeader("X-Internal-Token");
        if (token == null || !token.equals(internalToken)) {
            return R.fail("无权访问");
        }
        // TODO(Phase 9/10): 校验 body.platformId 归属 + 写入 MQ 消费聚合
        return R.ok(true);
    }

    private LocalDate[] parseRange(String from, String to) {
        LocalDate now = LocalDate.now(ZoneId.of(statsZoneId));
        LocalDate f = from == null || from.isEmpty() ? now.minusDays(30) : LocalDate.parse(from);
        LocalDate t = to == null || to.isEmpty() ? now : LocalDate.parse(to);
        return new LocalDate[]{f, t};
    }
}