// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.trace;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 链路 ID 过滤器：请求进入时把 traceId 写入 MDC，响应结束后清理。
 *
 * <p>必须是最外层过滤器（{@code HIGHEST_PRECEDENCE}），否则内层过滤器与业务日志拿不到 traceId。
 * 覆写 {@code shouldNotFilterErrorDispatch()} 返回 false：Spring 默认跳过 ERROR 转发，
 * 而 {@code /error} 里打的日志恰恰是排障最需要带 traceId 的那几条。</p>
 *
 * @author sander
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

    /** 同一次请求内复用 traceId：ERROR 转发时 MDC 已被清理，靠这个属性取回同一个值 */
    private static final String ATTR_TRACE_ID = TraceIdFilter.class.getName() + ".traceId";

    /** 响应头，前端报错时可直接贴给后端定位 */
    public static final String HEADER_TRACE_ID = "X-Trace-Id";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String traceId = (String) request.getAttribute(ATTR_TRACE_ID);
        if (traceId == null || traceId.isEmpty()) {
            traceId = TraceContext.resolve(request.getHeader(HEADER_TRACE_ID));
            request.setAttribute(ATTR_TRACE_ID, traceId);
        }
        TraceContext.set(traceId);
        response.setHeader(HEADER_TRACE_ID, traceId);
        try {
            chain.doFilter(request, response);
        } finally {
            TraceContext.clear();
        }
    }

    @Override
    protected boolean shouldNotFilterErrorDispatch() {
        return false;
    }

    /**
     * ASYNC 转发同样要过滤：默认返回 true 会让 startAsync 之后的线程没有 traceId，
     * 而异步处理里的日志恰恰最需要能串回原始请求。traceId 从请求属性里取，不会另生成。
     */
    @Override
    protected boolean shouldNotFilterAsyncDispatch() {
        return false;
    }
}
