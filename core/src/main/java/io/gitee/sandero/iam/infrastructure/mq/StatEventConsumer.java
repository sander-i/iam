// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.mq;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import io.gitee.sandero.iam.domain.service.AuthSessionService;
import io.gitee.sandero.iam.domain.service.StatAggregationService;
import io.gitee.sandero.iam.infrastructure.trace.TraceContext;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * 事件消费者（§9.4）：消费登录/登出事件 → stat_platform_daily 聚合 + auth_session 结算。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StatEventConsumer {

    private final StatAggregationService statAggregationService;
    private final AuthSessionService authSessionService;

    @RabbitListener(queues = AmqpConfig.QUEUE_LOGIN)
    public void onLogin(AuthEvent event) {
        // 消费线程不经过 TraceIdFilter，入口把 agent 的 traceId 绑到 MDC，出来无条件清理
        TraceContext.runBound(() -> doOnLogin(event));
    }

    private void doOnLogin(AuthEvent event) {
        if (event == null) {
            log.warn("收到空登录事件，忽略");
            return;
        }
        if (event.getPlatformId() == null) {
            log.warn("登录事件缺少 platformId，跳过统计聚合 eventId={}", event.getEventId());
            return;
        }
        boolean success = "SUCCESS".equals(event.getResult());
        statAggregationService.onLogin(event.getEventId(), event.getPlatformId(), event.getUserId(), success,
                event.getOccurredAt() == null ? System.currentTimeMillis() : event.getOccurredAt());
    }

    @RabbitListener(queues = AmqpConfig.QUEUE_LOGOUT)
    public void onLogout(AuthEvent event) {
        TraceContext.runBound(() -> doOnLogout(event));
    }

    private void doOnLogout(AuthEvent event) {
        if (event == null) {
            log.warn("收到空登出事件，忽略");
            return;
        }
        // 先结算再聚合：聚合异常会触发 MQ 重试，若先聚合则失败时会话结算被跳过，
        // 消息重试耗尽后被丢弃，会话将停留在 status=1 直到 5 分钟兜底扫描。
        if (event.getSessionId() != null) {
            // 会话结算：logout_type=0(主动登出)
            authSessionService.settle(event.getSessionId(), 0);
        }
        // 平台缺失只影响统计聚合；会话已在上方结算，否则 auth_session 会永久停留在 status=1
        if (event.getPlatformId() == null) {
            log.warn("登出事件缺少 platformId，跳过统计聚合但仍结算会话 eventId={} sessionId={}",
                    event.getEventId(), event.getSessionId());
            return;
        }
        long duration = event.getDurationSeconds() == null ? 0L : event.getDurationSeconds();
        statAggregationService.onLogout(event.getEventId(), event.getPlatformId(), duration,
                event.getOccurredAt() == null ? System.currentTimeMillis() : event.getOccurredAt());
    }

    @RabbitListener(queues = AmqpConfig.QUEUE_HEARTBEAT)
    public void onHeartbeat(AuthEvent event) {
        TraceContext.runBound(() -> doOnHeartbeat(event));
    }

    private void doOnHeartbeat(AuthEvent event) {
        // 心跳仅用于续期，不落库（§9.4：心跳异步聚合写 last_active_time）
        if (event == null) {
            return;
        }
        log.debug("收到心跳事件 sessionId={}", event.getSessionId());
    }
}
