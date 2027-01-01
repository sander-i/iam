// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.trace;

import feign.RequestTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FeignTraceConfigurationTest {

    private final FeignTraceConfiguration configuration = new FeignTraceConfiguration();

    @AfterEach
    void tearDown() {
        TraceContext.clear();
    }

    @Test
    void 已绑定_traceId_时带_X_Trace_Id_头() {
        TraceContext.set("abcdef0123456789");
        RequestTemplate template = new RequestTemplate();

        configuration.traceIdRequestInterceptor().apply(template);

        assertThat(template.headers().get(FeignTraceConfiguration.HEADER_TRACE_ID))
                .containsExactly("abcdef0123456789");
    }

    @Test
    void 未绑定_traceId_时不加头_让下游自己生成() {
        RequestTemplate template = new RequestTemplate();

        configuration.traceIdRequestInterceptor().apply(template);

        assertThat(template.headers()).doesNotContainKey(FeignTraceConfiguration.HEADER_TRACE_ID);
    }
}
