// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.config;

import io.gitee.sandero.sso.api.KissoClient;
import io.gitee.sandero.sso.api.KissoTokenClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Configuration;

/**
 * <p>
 * 条件化启用Feign客户端配置
 * </p>
 *
 * @author sander 2025/01/31
 */
@Configuration
@ConditionalOnProperty(
    name = "feign.autoconfiguration.enabled", 
    havingValue = "true", 
    matchIfMissing = true
)
@EnableFeignClients(clients = {KissoClient.class, KissoTokenClient.class})
public class ConditionalFeignConfig {
}