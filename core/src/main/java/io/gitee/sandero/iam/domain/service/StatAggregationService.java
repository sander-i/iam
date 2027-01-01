// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import io.gitee.sandero.iam.infrastructure.repository.StatEventDedupMapper;
import io.gitee.sandero.iam.infrastructure.repository.StatPlatformDailyMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * 平台日聚合器（§9.4）：消费 AUTH_LOGIN/AUTH_LOGOUT 等事件 → 原子累加 stat_platform_daily。
 * 事件去重：stat_event_dedup (event_id, consumer_group)，幂等。
 * 由 MQ 消费者调用。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StatAggregationService {

    private static final String GROUP = "iam-stat-aggregator";

    /** 统计日按业务时区切分，避免多实例时区不同导致同日事件落入不同分桶；读写两侧共用 iam.stats.zone。 */
    @Value("${iam.stats.zone:Asia/Shanghai}")
    private String statsZoneId = "Asia/Shanghai";

    private final StatPlatformDailyMapper statPlatformDailyMapper;
    private final StatEventDedupMapper statEventDedupMapper;

    /** 登录事件：累计 login_count / login_fail_count / active_users（活跃用户按 用户+日 去重）。 */
    @Transactional(rollbackFor = Exception.class)
    public void onLogin(String eventId, Long platformId, Long userId, boolean success, long occurredAtMillis) {
        if (!dedup(eventId)) {
            return;
        }
        LocalDate date = toDate(occurredAtMillis);
        // 活跃用户仅对成功登录累计，且同一用户当日只计一次
        int activeDelta = (success && userId != null && dedupActiveUser(platformId, userId, date)) ? 1 : 0;
        statPlatformDailyMapper.increment(platformId, date,
                activeDelta, 0, 1, success ? 0 : 1, 0, 0L);
    }

    /** 登出事件：累计 session_count / total_session_seconds / avg_session_seconds。 */
    @Transactional(rollbackFor = Exception.class)
    public void onLogout(String eventId, Long platformId, long durationSeconds, long occurredAtMillis) {
        if (!dedup(eventId)) {
            return;
        }
        LocalDate date = toDate(occurredAtMillis);
        statPlatformDailyMapper.increment(platformId, date, 0, 0, 0, 0, 1, durationSeconds);
    }

    /** 新增用户事件：累计 new_users。 */
    @Transactional(rollbackFor = Exception.class)
    public void onNewUser(String eventId, Long platformId, long occurredAtMillis) {
        if (!dedup(eventId)) {
            return;
        }
        LocalDate date = toDate(occurredAtMillis);
        statPlatformDailyMapper.increment(platformId, date, 0, 1, 0, 0, 0, 0L);
    }

    private boolean dedup(String eventId) {
        return dedup(eventId, GROUP);
    }

    private boolean dedup(String eventId, String group) {
        if (eventId == null || eventId.isEmpty()) {
            return true;
        }
        // INSERT IGNORE：已消费过则返回 0，不抛异常，因此不会污染所在事务
        return statEventDedupMapper.insertIgnore(eventId, group) > 0;
    }

    /** 活跃用户去重：同一平台同一用户同一统计日只累计一次。 */
    private boolean dedupActiveUser(Long platformId, Long userId, LocalDate date) {
        return dedup("au:" + platformId + ":" + userId + ":" + date, "iam-stat-active-user");
    }

    private LocalDate toDate(long millis) {
        return Instant.ofEpochMilli(millis).atZone(ZoneId.of(statsZoneId)).toLocalDate();
    }
}
