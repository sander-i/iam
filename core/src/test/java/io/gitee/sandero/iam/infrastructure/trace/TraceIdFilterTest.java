// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.trace;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class TraceIdFilterTest {

    private final TraceIdFilter filter = new TraceIdFilter();

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    void 请求处理期间_MDC_中有非空_traceId_且写入响应头() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/ping");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> duringRequest = new AtomicReference<>();

        filter.doFilter(request, response, (req, res) ->
                duringRequest.set(MDC.get(TraceContext.MDC_KEY)));

        assertThat(duringRequest.get()).isNotBlank();
        assertThat(response.getHeader(TraceIdFilter.HEADER_TRACE_ID))
                .isEqualTo(duringRequest.get());
    }

    @Test
    void 请求结束后_MDC_被清理() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/ping");

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(MDC.get(TraceContext.MDC_KEY)).isNull();
    }

    @Test
    void ERROR_转发沿用同一个_traceId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/boom");
        MockHttpServletResponse first = new MockHttpServletResponse();
        filter.doFilter(request, first, new MockFilterChain());
        String firstTraceId = first.getHeader(TraceIdFilter.HEADER_TRACE_ID);

        // 容器转发到 /error 时两个条件同时成立：dispatcherType=ERROR 且带 error.request_uri。
        // 只设 dispatcherType 时 OncePerRequestFilter 不会判定为 error dispatch，测试会空转。
        request.setDispatcherType(jakarta.servlet.DispatcherType.ERROR);
        request.setAttribute(org.springframework.web.util.WebUtils.ERROR_REQUEST_URI_ATTRIBUTE, "/boom");
        MockHttpServletResponse second = new MockHttpServletResponse();
        filter.doFilter(request, second, new MockFilterChain());

        assertThat(second.getHeader(TraceIdFilter.HEADER_TRACE_ID)).isEqualTo(firstTraceId);
    }

    @Test
    void ASYNC_转发沿用同一个_traceId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/async");
        MockHttpServletResponse first = new MockHttpServletResponse();
        filter.doFilter(request, first, new MockFilterChain());
        String firstTraceId = first.getHeader(TraceIdFilter.HEADER_TRACE_ID);

        request.setDispatcherType(jakarta.servlet.DispatcherType.ASYNC);
        MockHttpServletResponse second = new MockHttpServletResponse();
        AtomicReference<String> duringAsync = new AtomicReference<>();
        filter.doFilter(request, second, (req, res) -> duringAsync.set(MDC.get(TraceContext.MDC_KEY)));

        assertThat(duringAsync.get()).isEqualTo(firstTraceId);
        assertThat(second.getHeader(TraceIdFilter.HEADER_TRACE_ID)).isEqualTo(firstTraceId);
    }

    @Test
    void 上游传入的_X_Trace_Id_在无_agent_时被沿用() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/ping");
        request.addHeader("X-Trace-Id", "upstream0123456789");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getHeader(TraceIdFilter.HEADER_TRACE_ID))
                .isEqualTo("upstream0123456789");
    }
}
