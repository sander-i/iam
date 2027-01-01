// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.util;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Set;

/**
 * 认证会话 Redis 层（§9.4）：在线集合 / 会话详情 / shadow key / 在线峰值。
 * 键：iam:online:{platformId}、iam:session:{sessionId}、iam:session_meta:{sessionId}、iam:peak:{platformId}:{yyyyMMdd}。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthSessionRedisService {

    private static final long SESSION_TTL_SECONDS = 1800L; // 空闲超时 30 分钟
    private static final long META_TTL_SECONDS = 1860L;    // = 会话 TTL + 60s

    private final RedisUtil redisUtil;

    /** 登录：写在线集合 + 会话详情 + shadow key（TTL），并刷新在线峰值。 */
    public void onLogin(Long platformId, String sessionId, Long userId, Long accountId,
                        String ip, String device) {
        long now = System.currentTimeMillis();
        String sessionKey = "iam:session:" + sessionId;
        String metaKey = "iam:session_meta:" + sessionId;
        redisUtil.sAdd("iam:online:" + platformId, sessionId);
        redisUtil.hSet(sessionKey, "user_id", String.valueOf(userId));
        redisUtil.hSet(sessionKey, "platform_id", String.valueOf(platformId));
        redisUtil.hSet(sessionKey, "login_time", String.valueOf(now));
        redisUtil.hSet(sessionKey, "last_active", String.valueOf(now));
        redisUtil.hSet(sessionKey, "ip", ip == null ? "" : ip);
        redisUtil.hSet(sessionKey, "device", device == null ? "" : device);
        redisUtil.expire(sessionKey, SESSION_TTL_SECONDS);
        redisUtil.hSet(metaKey, "platform_id", String.valueOf(platformId));
        redisUtil.hSet(metaKey, "user_id", String.valueOf(userId));
        // accountId 可能为空（当前调用方传入 null）；写入字面量 "null" 会让下游按 Long 解析时抛异常
        if (accountId != null) {
            redisUtil.hSet(metaKey, "account_id", String.valueOf(accountId));
        }
        redisUtil.hSet(metaKey, "login_time", String.valueOf(now));
        redisUtil.expire(metaKey, META_TTL_SECONDS);
        updatePeak(platformId);
    }

    /** 心跳：刷新 last_active + 续期（主 key 与 shadow key 都要续期）。 */
    public void onHeartbeat(String sessionId) {
        String sessionKey = "iam:session:" + sessionId;
        String metaKey = "iam:session_meta:" + sessionId;
        redisUtil.hSet(sessionKey, "last_active", String.valueOf(System.currentTimeMillis()));
        redisUtil.expire(sessionKey, SESSION_TTL_SECONDS);
        redisUtil.expire(metaKey, META_TTL_SECONDS);
    }

    /** 登出：移出在线集合 + 删详情 + 删 shadow key。 */
    public void onLogout(Long platformId, String sessionId) {
        redisUtil.sRem("iam:online:" + platformId, sessionId);
        redisUtil.delete("iam:session:" + sessionId);
        redisUtil.delete("iam:session_meta:" + sessionId);
    }

    public long onlineCount(Long platformId) {
        Long n = redisUtil.sCard("iam:online:" + platformId);
        return n == null ? 0L : n;
    }

    public Set<String> listOnline(Long platformId) {
        return redisUtil.sMembers("iam:online:" + platformId);
    }

    /** 读 shadow key 元数据（供过期结算消费者取 platform/user/account/login_time）。 */
    public java.util.Map<String, String> readMeta(String sessionId) {
        String metaKey = "iam:session_meta:" + sessionId;
        java.util.Map<String, String> meta = new java.util.HashMap<>();
        for (String f : new String[]{"platform_id", "user_id", "account_id", "login_time"}) {
            String v = redisUtil.hGet(metaKey, f);
            if (v != null) {
                meta.put(f, v);
            }
        }
        return meta;
    }

    /** 在线峰值：SCARD 与当日峰值比较后更新（非原子，生产建议 Lua 保证原子性）。 */
    public long updatePeak(Long platformId) {
        long n = onlineCount(platformId);
        String today = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String peakKey = "iam:peak:" + platformId + ":" + today;
        try {
            String cur = redisUtil.get(peakKey);
            long peak = cur == null ? 0L : Long.parseLong(cur);
            if (n > peak) {
                redisUtil.set(peakKey, String.valueOf(n), 86400L);
            }
        } catch (Exception e) {
            log.warn("在线峰值更新失败：{}", e.getMessage());
        }
        return n;
    }
}
