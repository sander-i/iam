// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.trace;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import static org.assertj.core.api.Assertions.assertThat;

class TraceContextTest {

    @AfterEach
    void tearDown() {
        TraceContext.clear();
        MDC.clear();
    }

    @Test
    void bindCurrentThread_不覆盖已绑定的值() {
        TraceContext.set("bound0123456789");

        TraceContext.bindCurrentThread();

        assertThat(TraceContext.get()).isEqualTo("bound0123456789");
        assertThat(MDC.get(TraceContext.MDC_KEY)).isEqualTo("bound0123456789");
    }

    @Test
    void bindCurrentThread_无_agent_上下文时不写入也不抛异常() {
        TraceContext.bindCurrentThread();

        // 无 agent 时 Toolkit 返回空串，不应塞入空值
        assertThat(MDC.get(TraceContext.MDC_KEY)).isNullOrEmpty();
    }

    @Test
    void clear_同时清掉_ThreadLocal_与_MDC() {
        TraceContext.set("abcdef0123456789");

        TraceContext.clear();

        assertThat(TraceContext.get()).isNull();
        assertThat(MDC.get(TraceContext.MDC_KEY)).isNull();
    }
}
