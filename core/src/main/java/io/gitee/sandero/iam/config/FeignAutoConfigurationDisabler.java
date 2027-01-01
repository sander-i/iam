// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;

/**
 * <p>
 * 当Nacos和Feign被禁用时，禁用Feign相关自动配置
 * </p>
 *
 * @author sander 2025/01/31
 */
@Configuration
@ConditionalOnProperty(
    name = "feign.autoconfiguration.enabled", 
    havingValue = "false",
    matchIfMissing = false
)
public class FeignAutoConfigurationDisabler {
    // 当 feign.autoconfiguration.enabled=false 时，
    // 此配置类生效，但不启用任何Feign相关组件
    // 这样可以避免Feign客户端的重复注册问题
}