// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.mq;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import io.gitee.sandero.iam.domain.service.AuthSessionService;
import io.gitee.sandero.iam.infrastructure.util.AuthSessionRedisService;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * 会话过期消费者（§9.4）：订阅 __keyevent@*__:expired，iam:session:{sessionId} 过期时结算 auth_session。
 * 依赖 Redis 配置 notify-keyspace-events Ex。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SessionExpiryListener implements MessageListener {

    private static final String SESSION_PREFIX = "iam:session:";

    private final AuthSessionRedisService authSessionRedisService;
    private final AuthSessionService authSessionService;

    @Override
    public void onMessage(Message message, byte[] pattern) {
        String key = message.getBody() == null ? null : new String(message.getBody(), StandardCharsets.UTF_8);
        if (key == null || !key.startsWith(SESSION_PREFIX)) {
            return;
        }
        String sessionId = key.substring(SESSION_PREFIX.length());
        if (sessionId.isEmpty()) {
            return;
        }
        // shadow key 仅用于日志上下文；元数据读取失败按“无元数据”处理，
        // 保证结算始终执行，否则 Redis 抖动会让会话永久停留在 status=1
        java.util.Map<String, String> meta;
        try {
            meta = authSessionRedisService.readMeta(sessionId);
        } catch (Exception e) {
            meta = java.util.Collections.emptyMap();
        }
        if (meta.isEmpty()) {
            log.warn("会话过期但元数据缺失，仍尝试结算 sessionId={}", sessionId);
        }
        try {
            // logout_type=1 空闲超时（§9.4）；返回 0 表示已被其它路径结算或心跳已续期
            if (authSessionService.settle(sessionId, 1) > 0) {
                log.info("会话空闲超时结算完成 sessionId={}", sessionId);
            } else {
                log.debug("会话无需结算（已结算或已续期） sessionId={}", sessionId);
            }
        } catch (Exception e) {
            log.warn("会话过期结算失败 sessionId={}：{}", sessionId, e.getMessage());
        }
    }
}
