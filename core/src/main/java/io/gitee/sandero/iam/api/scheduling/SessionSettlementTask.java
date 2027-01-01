// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.scheduling;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import io.gitee.sandero.iam.common.entity.AuthSession;
import io.gitee.sandero.iam.domain.service.AuthSessionService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 会话过期结算定时兜底（§9.4）：扫 status=1 且 expire_time < now-5min 的记录（处理 Redis 过期事件漏消费），
 * logout_type=3（会话过期）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SessionSettlementTask {

    private final AuthSessionService authSessionService;

    @Scheduled(fixedDelay = 5 * 60 * 1000)
    public void settleStaleSessions() {
        LocalDateTime threshold = LocalDateTime.now().minusMinutes(5);
        List<AuthSession> stale;
        try {
            stale = authSessionService.listStale(threshold);
        } catch (Exception e) {
            log.warn("扫描过期会话失败：{}", e.getMessage());
            return;
        }
        if (stale == null || stale.isEmpty()) {
            return;
        }
        int settled = 0;
        for (AuthSession session : stale) {
            try {
                // 已结算/已被心跳续期的会话返回 0，不重复计数
                if (authSessionService.settle(session.getSessionId(), 3) > 0) {
                    settled++;
                }
            } catch (Exception e) {
                log.warn("结算过期会话失败 sessionId={}：{}", session.getSessionId(), e.getMessage());
            }
        }
        log.info("会话过期结算兜底完成：{} 个", settled);
    }
}
