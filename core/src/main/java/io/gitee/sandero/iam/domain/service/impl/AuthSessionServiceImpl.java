// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.gitee.sandero.iam.common.entity.AuthSession;
import io.gitee.sandero.iam.domain.service.AuthSessionService;
import io.gitee.sandero.iam.infrastructure.repository.AuthSessionMapper;
import io.gitee.sandero.iam.infrastructure.util.AuthSessionRedisService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * 认证会话域服务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthSessionServiceImpl extends ServiceImpl<AuthSessionMapper, AuthSession>
        implements AuthSessionService {

    private final AuthSessionRedisService authSessionRedisService;

    @Override
    public AuthSession getBySessionId(String sessionId) {
        return lambdaQuery().eq(AuthSession::getSessionId, sessionId).one();
    }

    /**
     * 在线会话口径：status=1、平台未删、且 expire_time 未到。
     *
     * 不额外叠加 last_active_time 条件：所有写入路径（createOnLogin / touchByUser）
     * 都保持 expire_time = last_active_time + 30min，两个判据恒等价，
     * 加 OR 只会让查询走不到索引。
     */
    private LambdaQueryChainWrapper<AuthSession> onlineScope(Long platformId) {
        return lambdaQuery()
                .eq(platformId != null, AuthSession::getPlatformId, platformId)
                .eq(AuthSession::getStatus, 1)
                .eq(AuthSession::getPlatformDeleted, 0)
                .gt(AuthSession::getExpireTime, LocalDateTime.now());
    }

    /** 在线用户列表：按用户去重，保留每个用户最近一次登录的在线会话。 */
    @Override
    public List<AuthSession> listOnline(Long platformId) {
        List<AuthSession> sessions = onlineScope(platformId)
                .orderByDesc(AuthSession::getLoginTime)
                .list();
        Map<Object, AuthSession> latestByUser = new java.util.LinkedHashMap<>();
        for (AuthSession session : sessions) {
            Object key = session.getUserId() != null ? session.getUserId() : session.getSessionId();
            latestByUser.putIfAbsent(key, session);
        }
        return new java.util.ArrayList<>(latestByUser.values());
    }

    @Override
    public List<AuthSession> listOnlineAll() {
        return listOnline(null);
    }

    @Override
    public long countOnlineUsers(Long platformId) {
        return onlineScope(platformId)
                .select(AuthSession::getUserId)
                .groupBy(AuthSession::getUserId)
                .list().size();
    }

    /** 活跃口径：登录时间或最后活跃时间落在区间内。 */
    private LambdaQueryChainWrapper<AuthSession> activeScope(Long platformId, LocalDateTime from, LocalDateTime to) {
        return lambdaQuery()
                .eq(platformId != null, AuthSession::getPlatformId, platformId)
                .eq(AuthSession::getPlatformDeleted, 0)
                .and(w -> w
                        .ge(AuthSession::getLoginTime, from).lt(AuthSession::getLoginTime, to)
                        .or()
                        .ge(AuthSession::getLastActiveTime, from).lt(AuthSession::getLastActiveTime, to));
    }

    @Override
    public long countActiveUsers(Long platformId, LocalDate date) {
        LocalDateTime dayStart = date.atStartOfDay();
        LocalDateTime dayEnd = date.plusDays(1).atStartOfDay();
        return activeScope(platformId, dayStart, dayEnd)
                .select(AuthSession::getUserId)
                .groupBy(AuthSession::getUserId)
                .list().size();
    }

    @Override
    public Map<LocalDate, Long> queryActiveUsersByDate(Long platformId, LocalDate from, LocalDate to) {
        Map<LocalDate, Long> result = new TreeMap<>();
        if (from == null || to == null || to.isBefore(from)) {
            return result;
        }
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = to.plusDays(1).atStartOfDay();
        List<AuthSession> rows = activeScope(platformId, start, end)
                .select(AuthSession::getUserId, AuthSession::getLoginTime, AuthSession::getLastActiveTime)
                .list();
        Map<LocalDate, Set<Long>> usersByDate = new HashMap<>();
        for (AuthSession s : rows) {
            if (s.getUserId() == null) {
                continue;
            }
            if (inRange(s.getLoginTime(), start, end)) {
                usersByDate.computeIfAbsent(s.getLoginTime().toLocalDate(), k -> new HashSet<>()).add(s.getUserId());
            }
            if (inRange(s.getLastActiveTime(), start, end)) {
                usersByDate.computeIfAbsent(s.getLastActiveTime().toLocalDate(), k -> new HashSet<>()).add(s.getUserId());
            }
        }
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            result.put(d, (long) usersByDate.getOrDefault(d, Set.of()).size());
        }
        return result;
    }

    private boolean inRange(LocalDateTime t, LocalDateTime from, LocalDateTime to) {
        return t != null && !t.isBefore(from) && t.isBefore(to);
    }

    @Override
    public int onlinePeak(Long platformId, LocalDate date) {
        LocalDateTime dayStart = date.atStartOfDay();
        LocalDateTime dayEnd = date.plusDays(1).atStartOfDay();
        List<AuthSession> sessions = lambdaQuery()
                .select(AuthSession::getSessionId, AuthSession::getUserId, AuthSession::getLoginTime,
                        AuthSession::getLastActiveTime, AuthSession::getExpireTime,
                        AuthSession::getLogoutTime, AuthSession::getStatus)
                .eq(platformId != null, AuthSession::getPlatformId, platformId)
                .eq(AuthSession::getPlatformDeleted, 0)
                .lt(AuthSession::getLoginTime, dayEnd)
                .and(w -> w.isNull(AuthSession::getLogoutTime).or().ge(AuthSession::getLogoutTime, dayStart))
                .list();

        long dayStartMillis = toMillis(dayStart);
        long dayEndMillis = toMillis(dayEnd);
        LocalDateTime now = LocalDateTime.now();
        Map<Object, List<long[]>> intervalsByUser = new HashMap<>();
        for (AuthSession s : sessions) {
            if (s.getLoginTime() == null) {
                continue;
            }
            long start = Math.max(toMillis(s.getLoginTime()), dayStartMillis);
            LocalDateTime endTime;
            if (s.getLogoutTime() != null) {
                endTime = s.getLogoutTime();
            } else if (Integer.valueOf(1).equals(s.getStatus())) {
                // 在线会话按当前时间计；已超过空闲过期时间的按过期时间截止
                endTime = now;
                if (s.getExpireTime() != null && s.getExpireTime().isBefore(endTime)) {
                    endTime = s.getExpireTime();
                }
            } else if (s.getLastActiveTime() != null) {
                endTime = s.getLastActiveTime();
            } else {
                endTime = s.getExpireTime();
            }
            if (endTime == null) {
                endTime = now;
            }
            long end = Math.min(toMillis(endTime), dayEndMillis);
            if (end <= start) {
                continue;
            }
            Object key = s.getUserId() != null ? s.getUserId() : s.getSessionId();
            intervalsByUser.computeIfAbsent(key, k -> new ArrayList<>()).add(new long[]{start, end});
        }

        List<long[]> events = new ArrayList<>();
        for (List<long[]> intervals : intervalsByUser.values()) {
            intervals.sort(Comparator.comparingLong((long[] a) -> a[0]));
            long cursorStart = intervals.get(0)[0];
            long cursorEnd = intervals.get(0)[1];
            for (int i = 1; i < intervals.size(); i++) {
                long[] cur = intervals.get(i);
                if (cur[0] <= cursorEnd) {
                    cursorEnd = Math.max(cursorEnd, cur[1]);
                } else {
                    events.add(new long[]{cursorStart, 1});
                    events.add(new long[]{cursorEnd, -1});
                    cursorStart = cur[0];
                    cursorEnd = cur[1];
                }
            }
            events.add(new long[]{cursorStart, 1});
            events.add(new long[]{cursorEnd, -1});
        }
        // 半开区间 [start,end)：同一时刻先减后加
        events.sort((a, b) -> a[0] != b[0] ? Long.compare(a[0], b[0]) : Long.compare(a[1], b[1]));
        int current = 0;
        int peak = 0;
        for (long[] e : events) {
            current += (int) e[1];
            peak = Math.max(peak, current);
        }
        return peak;
    }

    private long toMillis(LocalDateTime t) {
        return t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    @Override
    public BigDecimal avgSessionSeconds(Long platformId, LocalDate date) {
        LocalDateTime dayStart = date.atStartOfDay();
        LocalDateTime dayEnd = date.plusDays(1).atStartOfDay();
        List<AuthSession> rows = lambdaQuery()
                .select(AuthSession::getDurationSeconds)
                .eq(platformId != null, AuthSession::getPlatformId, platformId)
                .eq(AuthSession::getPlatformDeleted, 0)
                .eq(AuthSession::getStatus, 0)
                .isNotNull(AuthSession::getDurationSeconds)
                .ge(AuthSession::getLogoutTime, dayStart)
                .lt(AuthSession::getLogoutTime, dayEnd)
                .list();
        if (rows.isEmpty()) {
            return null;
        }
        long total = 0L;
        for (AuthSession s : rows) {
            total += s.getDurationSeconds() == null ? 0L : s.getDurationSeconds();
        }
        return BigDecimal.valueOf(total).divide(BigDecimal.valueOf(rows.size()), 2, RoundingMode.HALF_UP);
    }

    @Override
    public Map<LocalDate, long[]> querySessionDurationByDate(Long platformId, LocalDate from, LocalDate to) {
        Map<LocalDate, long[]> result = new TreeMap<>();
        if (from == null || to == null || to.isBefore(from)) {
            return result;
        }
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = to.plusDays(1).atStartOfDay();
        List<AuthSession> rows = lambdaQuery()
                .select(AuthSession::getLogoutTime, AuthSession::getDurationSeconds)
                .eq(platformId != null, AuthSession::getPlatformId, platformId)
                .eq(AuthSession::getPlatformDeleted, 0)
                .eq(AuthSession::getStatus, 0)
                .isNotNull(AuthSession::getLogoutTime)
                .ge(AuthSession::getLogoutTime, start)
                .lt(AuthSession::getLogoutTime, end)
                .list();
        for (AuthSession s : rows) {
            LocalDate d = s.getLogoutTime().toLocalDate();
            long[] acc = result.computeIfAbsent(d, k -> new long[2]);
            acc[0] += 1;
            acc[1] += s.getDurationSeconds() == null ? 0L : s.getDurationSeconds();
        }
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            result.putIfAbsent(d, new long[2]);
        }
        return result;
    }

    @Override
    public List<AuthSession> listActiveByDate(LocalDate date) {
        return listActiveByDate(null, date);
    }

    @Override
    public List<AuthSession> listActiveByDate(Long platformId, LocalDate date) {
        LocalDateTime dayStart = date.atStartOfDay();
        LocalDateTime dayEnd = date.plusDays(1).atStartOfDay();
        return activeScope(platformId, dayStart, dayEnd)
                .orderByAsc(AuthSession::getLoginTime)
                .list();
    }

    @Override
    public void createOnLogin(Long platformId, Long userId, String sessionId, String ip, String userAgent) {
        LocalDateTime now = LocalDateTime.now();
        // platform_id 非空：SSO 等跨平台登录记 0（全局），避免 NULL 插入失败导致会话/统计缺失
        Long effectivePlatformId = platformId == null ? 0L : platformId;
        AuthSession session = new AuthSession();
        session.setPlatformId(effectivePlatformId);
        session.setUserId(userId);
        session.setAccountId(0L);
        session.setSessionId(sessionId);
        session.setLoginTime(now);
        session.setLastActiveTime(now);
        session.setExpireTime(now.plusMinutes(30));
        session.setStatus(1);
        session.setIp(ip);
        session.setUserAgent(userAgent);
        session.setDevice("web");
        session.setPlatformDeleted(0);
        save(session);
        try {
            authSessionRedisService.onLogin(effectivePlatformId, sessionId, userId, null, ip, userAgent);
        } catch (Exception e) {
            // Redis 不可用不影响会话落库
        }
    }

    @Override
    public List<AuthSession> listStale(LocalDateTime threshold) {
        return lambdaQuery()
                .eq(AuthSession::getStatus, 1)
                .lt(threshold != null, AuthSession::getExpireTime, threshold)
                .list();
    }

    @Override
    public void touchByUser(Long userId) {
        if (userId == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        lambdaUpdate()
                .eq(AuthSession::getUserId, userId)
                .eq(AuthSession::getStatus, 1)
                .set(AuthSession::getLastActiveTime, now)
                .set(AuthSession::getExpireTime, now.plusMinutes(30))
                .update();
        // Redis 侧的会话详情也要续期，否则过期事件会提前触发结算
        try {
            for (AuthSession s : lambdaQuery()
                    .eq(AuthSession::getUserId, userId)
                    .eq(AuthSession::getStatus, 1)
                    .list()) {
                authSessionRedisService.onHeartbeat(s.getSessionId());
            }
        } catch (Exception e) {
            // Redis 不可用不影响续期落库
        }
    }

    @Override
    public int settle(String sessionId, Integer logoutType) {
        AuthSession session = getBySessionId(sessionId);
        if (session == null) {
            return 0;
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime from = session.getLoginTime() != null ? session.getLoginTime() : now;
        LocalDateTime to = session.getLastActiveTime() != null ? session.getLastActiveTime() : now;
        long seconds = Duration.between(from, to).getSeconds();
        if (seconds < 0) {
            seconds = 0;
        }
        // 条件更新：仅结算仍在线（status=1）的会话，避免主动登出/过期事件/定时兜底等多条路径重复覆盖。
        // 过期驱动的结算（logout_type 非 0）还要求会话确已过期，避免延迟/重投递的过期事件
        // 关闭心跳已续期（expire_time 被 extend）的会话；主动登出（0）不受 expire_time 约束。
        LambdaUpdateWrapper<AuthSession> wrapper = Wrappers.<AuthSession>lambdaUpdate()
                .eq(AuthSession::getSessionId, sessionId)
                .eq(AuthSession::getStatus, 1)
                .set(AuthSession::getStatus, 0)
                .set(AuthSession::getLogoutTime, now)
                .set(AuthSession::getLogoutType, logoutType)
                .set(AuthSession::getDurationSeconds, (int) seconds);
        if (logoutType != null && logoutType != 0) {
            wrapper.le(AuthSession::getExpireTime, now);
        }
        int affected = baseMapper.update(null, wrapper);
        if (affected == 0) {
            log.debug("会话无需结算（已结算或已续期） sessionId={} logoutType={}", sessionId, logoutType);
        }
        return affected;
    }
}