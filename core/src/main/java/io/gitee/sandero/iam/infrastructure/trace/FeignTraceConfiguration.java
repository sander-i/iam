// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.trace;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 让 Feign 调用带上链路 ID。
 *
 * <p>挂了 SkyWalking agent 时，跨服务 traceId 由 agent 通过 {@code sw8} 头传播，本拦截器
 * 是冗余的；但 agent 未挂载（本地开发、部分环境）时没有任何东西会传播它，iam → sso
 * 的调用就会各自生成一条新链路，按 traceId 无法把两端日志串起来。这里显式带上，
 * 让降级路径也成立。</p>
 *
 * <p>只在当前线程已绑定 traceId 时才加头：MQ 消费线程等场景绑不上就不加，
 * 让下游自己生成，而不是塞一个空值污染下游日志。</p>
 *
 * @author sander
 */
@Configuration
public class FeignTraceConfiguration {

    /** 与 TraceIdFilter 回写响应头同名的请求头，下游 TraceIdFilter 会读它 */
    static final String HEADER_TRACE_ID = "X-Trace-Id";

    @Bean
    public RequestInterceptor traceIdRequestInterceptor() {
        return (RequestTemplate template) -> {
            String traceId = TraceContext.get();
            if (traceId != null && !traceId.isEmpty()) {
                template.header(HEADER_TRACE_ID, traceId);
            }
        };
    }
}
