// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.trace;

import org.slf4j.MDC;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * 日志链路上下文。
 *
 * <p>traceId 优先取 SkyWalking agent 注入的值，agent 未挂载时回退到上游传入的
 * {@code X-Trace-Id}，最后才生成新的 UUID。取值顺序保证两点：挂了 agent 时日志里的
 * traceId 与 SkyWalking UI 里的完全一致，可以直接互查；本地开发没有 agent 时链路尾巴也不会断。</p>
 *
 * <p>MDC 键名固定为 {@code traceId}，与 logback-spring.xml 里的 {@code %X{traceId}} 对应。</p>
 *
 * @author sander
 */
public final class TraceContext {

    /** MDC 键名，logback 配置按此名取值 */
    public static final String MDC_KEY = "traceId";

    /** 上游传入值的合法形态，拒绝超长或含特殊字符的输入，避免日志注入 */
    private static final Pattern VALID = Pattern.compile("[A-Za-z0-9.-]{8,64}");

    private static final ThreadLocal<String> HOLDER = new ThreadLocal<>();

    private TraceContext() {
    }

    /**
     * 解析当前请求的 traceId。
     * 顺序：本线程已绑定 → SkyWalking agent → 上游 header → 新生成。
     *
     * @param upstreamHint 上游请求头带来的 traceId，可为 null
     * @return 非空 traceId
     */
    public static String resolve(String upstreamHint) {
        String bound = HOLDER.get();
        if (bound != null && !bound.isEmpty()) {
            return bound;
        }
        String sw = skywalkingTraceId();
        if (!sw.isEmpty()) {
            return sw;
        }
        if (upstreamHint != null && VALID.matcher(upstreamHint).matches()) {
            return upstreamHint;
        }
        return UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * 取 SkyWalking agent 的 traceId；agent 未挂载时 toolkit 返回空串（部分版本返回 "N/A"）。
     */
    private static String skywalkingTraceId() {
        String sw = org.apache.skywalking.apm.toolkit.trace.TraceContext.traceId();
        if (sw == null) {
            return "";
        }
        sw = sw.trim();
        return "N/A".equalsIgnoreCase(sw) ? "" : sw;
    }

    /**
     * 非 Web 线程（MQ 消费、定时任务、异步回调）入口调用：把 SkyWalking agent 的 traceId
     * 绑到当前线程的 MDC。
     *
     * <p>这类线程不经过 {@code TraceIdFilter}，MDC 是空的；但 agent 若在该线程上恢复了上下文
     * （例如 AMQP 消费到的消息带了 sw8 头），traceId 依然可取。已绑定或 agent 无线程上下文时
     * 不做任何改动，调用方仍需在 finally 里调 {@link #clear()}。</p>
     */
    public static void bindCurrentThread() {
        if (HOLDER.get() != null) {
            return;
        }
        String sw = skywalkingTraceId();
        if (!sw.isEmpty()) {
            set(sw);
        }
    }

    /**
     * 在非 Web 线程上带着 traceId 执行一段逻辑：入口先 {@link #bindCurrentThread()}，
     * 结束后无条件 {@link #clear()}（消费线程同样会被复用）。
     *
     * <p>典型用法：{@code @RabbitListener} 方法体包一层
     * {@code TraceContext.runBound(() -> doHandle(event))}。</p>
     *
     * @param action 要执行的动作
     */
    public static void runBound(Runnable action) {
        bindCurrentThread();
        try {
            action.run();
        } finally {
            clear();
        }
    }

    /**
     * 绑定 traceId 到当前线程与 MDC；传空等价于 {@link #clear()}。
     *
     * @param traceId traceId
     */
    public static void set(String traceId) {
        if (traceId == null || traceId.isEmpty()) {
            clear();
            return;
        }
        HOLDER.set(traceId);
        MDC.put(MDC_KEY, traceId);
    }

    /**
     * 当前线程已绑定的 traceId，未绑定时返回 null。
     */
    public static String get() {
        return HOLDER.get();
    }

    /**
     * 清理，必须在线程归还前调用：Web 容器线程是复用的，不清理会把上一次请求的 traceId 带进下一次。
     */
    public static void clear() {
        HOLDER.remove();
        MDC.remove(MDC_KEY);
    }
}
