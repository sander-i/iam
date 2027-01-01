// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.commons.util.InetUtils;
import org.springframework.cloud.commons.util.InetUtilsProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * Nacos配置降级处理
 * 当Nacos不可用时提供本地配置替代方案
 */
@Slf4j
@Configuration
public class NacosConfigFallback {

    /**
     * 当Nacos不可用时，提供本地InetUtils Bean
     * 避免因缺少Bean导致应用启动失败
     */
    @Bean
    public InetUtils inetUtils() {
        log.info("Creating fallback InetUtils bean for Nacos configuration");
        InetUtilsProperties properties = new InetUtilsProperties();
        return new InetUtils(properties);
    }

    /**
     * 获取本机IP地址
     * 用于服务注册发现的降级处理
     */
    @Bean
    public String localIpAddress() {
        try {
            InetAddress address = InetAddress.getLocalHost();
            String ip = address.getHostAddress();
            log.info("Local IP address: {}", ip);
            return ip;
        } catch (UnknownHostException e) {
            log.warn("Failed to get local IP address, using localhost");
            return "127.0.0.1";
        }
    }
}
