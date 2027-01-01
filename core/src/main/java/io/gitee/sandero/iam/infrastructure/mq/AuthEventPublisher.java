// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.mq;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * 认证事件发布器（§9.4 生产方）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    /** 发布登录事件（result=SUCCESS/FAIL）。返回是否成功投递到 MQ。 */
    public boolean publishLogin(Long platformId, Long userId, Long accountId, String sessionId,
                                boolean success, String ip, String device) {
        AuthEvent event = base(AuthEvent.AUTH_LOGIN, platformId, userId, accountId, sessionId, ip, device);
        event.setResult(success ? "SUCCESS" : "FAIL");
        return publish("auth.login", event);
    }

    /** 发布登出事件（durationSeconds 必带）。 */
    public boolean publishLogout(Long platformId, Long userId, Long accountId, String sessionId,
                                 long durationSeconds, String ip, String device) {
        AuthEvent event = base(AuthEvent.AUTH_LOGOUT, platformId, userId, accountId, sessionId, ip, device);
        event.setDurationSeconds(durationSeconds);
        return publish("auth.logout", event);
    }

    /** 发布心跳事件（eventId 分钟级幂等：heartbeat:{sessionId}:{yyyyMMddHHmm}）。 */
    public boolean publishHeartbeat(Long platformId, Long userId, String sessionId) {
        AuthEvent event = base(AuthEvent.AUTH_HEARTBEAT, platformId, userId, null, sessionId, null, null);
        event.setEventId("heartbeat:" + sessionId + ":" + java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmm")));
        return publish("auth.heartbeat", event);
    }

    private AuthEvent base(String type, Long platformId, Long userId, Long accountId,
                           String sessionId, String ip, String device) {
        AuthEvent event = new AuthEvent();
        event.setEventId(UUID.randomUUID().toString());
        event.setEventType(type);
        event.setPlatformId(platformId);
        event.setUserId(userId);
        event.setAccountId(accountId);
        event.setSessionId(sessionId);
        event.setOccurredAt(System.currentTimeMillis());
        event.setIp(ip);
        event.setDevice(device);
        return event;
    }

    private boolean publish(String routingKey, AuthEvent event) {
        try {
            rabbitTemplate.convertAndSend(AmqpConfig.EXCHANGE, routingKey, event);
            return true;
        } catch (Exception e) {
            log.warn("发布认证事件失败 {}：{}", routingKey, e.getMessage());
            return false;
        }
    }
}
