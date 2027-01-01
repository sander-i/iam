// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.mq;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.PatternTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

import java.nio.charset.StandardCharsets;

/**
 * Redis key 过期订阅（§9.4）：订阅 __keyevent@*__:expired，并确保 keyspace 通知开启。
 */
@Slf4j
@Configuration
public class RedisKeyExpiryConfig {

    private final RedisConnectionFactory connectionFactory;

    public RedisKeyExpiryConfig(RedisConnectionFactory connectionFactory) {
        this.connectionFactory = connectionFactory;
    }

    /**
     * 启动时确保 Redis 开启过期通知（等价 redis.conf notify-keyspace-events Ex）。
     * 无 CONFIG 权限或已配置时忽略失败。
     */
    @PostConstruct
    public void ensureKeyspaceNotifications() {
        try (RedisConnection conn = connectionFactory.getConnection()) {
            conn.execute("CONFIG",
                    "SET".getBytes(StandardCharsets.UTF_8),
                    "notify-keyspace-events".getBytes(StandardCharsets.UTF_8),
                    "Ex".getBytes(StandardCharsets.UTF_8));
            log.info("已确保 Redis notify-keyspace-events 包含 Ex");
        } catch (Exception e) {
            log.warn("设置 Redis notify-keyspace-events 失败（可能已配置或无 CONFIG 权限）：{}", e.getMessage());
        }
    }

    @Bean
    public RedisMessageListenerContainer keyExpiryContainer(RedisConnectionFactory connectionFactory,
                                                            SessionExpiryListener sessionExpiryListener) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener(sessionExpiryListener, new PatternTopic("__keyevent@*__:expired"));
        return container;
    }
}
