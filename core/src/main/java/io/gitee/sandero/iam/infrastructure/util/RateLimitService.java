// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.util;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 简单限流（§11）：IP+账号 维度计数，超限锁定。
 * 键：iam:rate:{scope}:{key}。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RateLimitService {

    private final RedisUtil redisUtil;

    /**
     * 尝试获取许可。
     *
     * @param scope        维度，如 login/register/captcha
     * @param key          IP+账号 等标识
     * @param limit        窗口内最大次数
     * @param windowSeconds 计数窗口（秒）
     * @param lockSeconds   超限锁定（秒）
     * @return true=放行，false=超限
     */
    public boolean tryAcquire(String scope, String key, int limit, long windowSeconds, long lockSeconds) {
        String redisKey = "iam:rate:" + scope + ":" + key;
        try {
            Long n = redisUtil.incr(redisKey);
            long count = n == null ? 0L : n;
            if (count == 1L) {
                redisUtil.expire(redisKey, windowSeconds);
            }
            if (count > limit) {
                // 超限：锁一段时间
                redisUtil.expire(redisKey, lockSeconds);
                return false;
            }
            return true;
        } catch (Exception e) {
            log.warn("限流计数失败，放行：{}", e.getMessage());
            return true;
        }
    }
}
