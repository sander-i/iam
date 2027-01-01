// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.mq;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.DefaultJackson2JavaTypeMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ 交换器/队列/绑定（§9.4）。路由键：auth.login / auth.logout / auth.heartbeat / biz.usage。
 */
@Configuration
public class AmqpConfig {

    public static final String EXCHANGE = "iam.auth.events";
    public static final String QUEUE_LOGIN = "iam.auth.login";
    public static final String QUEUE_LOGOUT = "iam.auth.logout";
    public static final String QUEUE_HEARTBEAT = "iam.auth.heartbeat";
    public static final String QUEUE_BIZ = "iam.biz.usage";

    @Bean
    public TopicExchange authEventExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    /**
     * JSON 序列化：避免默认 JDK 序列化在 Spring AMQP 3.x 被反序列化白名单拦截
     * （SecurityException: Attempt to deserialize unauthorized class ... AuthEvent）。
     * Spring Boot 自动配置会把该 bean 同时装配到 RabbitTemplate 与监听容器工厂。
     */
    @Bean
    public MessageConverter jsonMessageConverter(ObjectMapper objectMapper) {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter(objectMapper);
        DefaultJackson2JavaTypeMapper typeMapper = new DefaultJackson2JavaTypeMapper();
        typeMapper.setTrustedPackages("io.gitee.sandero.iam.infrastructure.mq");
        converter.setJavaTypeMapper(typeMapper);
        return converter;
    }

    @Bean
    public Queue loginQueue() {
        return new Queue(QUEUE_LOGIN, true);
    }

    @Bean
    public Queue logoutQueue() {
        return new Queue(QUEUE_LOGOUT, true);
    }

    @Bean
    public Queue heartbeatQueue() {
        return new Queue(QUEUE_HEARTBEAT, true);
    }

    @Bean
    public Queue bizQueue() {
        return new Queue(QUEUE_BIZ, true);
    }

    @Bean
    public Binding loginBinding() {
        return BindingBuilder.bind(loginQueue()).to(authEventExchange()).with("auth.login");
    }

    @Bean
    public Binding logoutBinding() {
        return BindingBuilder.bind(logoutQueue()).to(authEventExchange()).with("auth.logout");
    }

    @Bean
    public Binding heartbeatBinding() {
        return BindingBuilder.bind(heartbeatQueue()).to(authEventExchange()).with("auth.heartbeat");
    }

    @Bean
    public Binding bizBinding() {
        return BindingBuilder.bind(bizQueue()).to(authEventExchange()).with("biz.usage");
    }
}
