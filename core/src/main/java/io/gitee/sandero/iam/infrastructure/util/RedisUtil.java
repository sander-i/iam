// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.util;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Redis 工具（String 序列化，覆盖权限缓存 / 在线 / 峰值 / 登录失败锁定所需操作）。
 */
@Component
public class RedisUtil {

    private final StringRedisTemplate redis;

    public RedisUtil(StringRedisTemplate redis) {
        this.redis = redis;
    }

    // ---- 通用 ----
    public boolean hasKey(String key) {
        return Boolean.TRUE.equals(redis.hasKey(key));
    }

    public boolean delete(String key) {
        return Boolean.TRUE.equals(redis.delete(key));
    }

    public boolean expire(String key, long seconds) {
        return Boolean.TRUE.equals(redis.expire(key, seconds, TimeUnit.SECONDS));
    }

    // ---- String ----
    public String get(String key) {
        return redis.opsForValue().get(key);
    }

    public void set(String key, String value) {
        redis.opsForValue().set(key, value);
    }

    public void set(String key, String value, long seconds) {
        if (seconds > 0) {
            redis.opsForValue().set(key, value, seconds, TimeUnit.SECONDS);
        } else {
            set(key, value);
        }
    }

    /** 原子自增，返回自增后的值（用于登录失败锁定 / 限流计数）。 */
    public Long incr(String key) {
        return redis.opsForValue().increment(key);
    }

    // ---- Set（权限缓存 / 在线集合） ----
    public Long sAdd(String key, String... values) {
        return redis.opsForSet().add(key, values);
    }

    public Long sAdd(String key, Collection<String> values) {
        if (values == null || values.isEmpty()) {
            return 0L;
        }
        return redis.opsForSet().add(key, values.toArray(new String[0]));
    }

    public Set<String> sMembers(String key) {
        return redis.opsForSet().members(key);
    }

    public Long sRem(String key, String... values) {
        return redis.opsForSet().remove(key, (Object[]) values);
    }

    public Long sCard(String key) {
        return redis.opsForSet().size(key);
    }

    // ---- Hash（会话详情 / shadow key） ----
    public void hSet(String key, String hashKey, String value) {
        redis.opsForHash().put(key, hashKey, value);
    }

    public String hGet(String key, String hashKey) {
        Object v = redis.opsForHash().get(key, hashKey);
        return v == null ? null : String.valueOf(v);
    }

    public void hDel(String key, String... hashKeys) {
        redis.opsForHash().delete(key, (Object[]) hashKeys);
    }
}
