// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.config;

import com.baomidou.kisso.SSOHelper;
import com.baomidou.kisso.security.token.SSOToken;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import io.gitee.sandero.iam.domain.service.AuthSessionService;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.concurrent.ConcurrentHashMap;

/**
 * 会话续期拦截器：每个带 SSO token 的请求刷新该用户在线会话的 expire_time。
 *
 * 必须独立于 AdminAccessInterceptor —— 后者对 @LoginIgnore 端点直接放行，
 * 而首页看板用的 /internal/dashboard/* 全部是 @LoginIgnore，挂在它上面永远不会续期，
 * 导致登录 30 分钟后在线用户列表为空（onlineScope 要求 expire_time > now）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SessionTouchInterceptor implements HandlerInterceptor {

    /** 同一用户两次续期之间的最小间隔，避免高频轮询把 auth_session 写成热点行 */
    private static final long TOUCH_INTERVAL_MS = 60_000L;

    private final AuthSessionService authSessionService;
    private final ConcurrentHashMap<Long, Long> lastTouch = new ConcurrentHashMap<>();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        SSOToken token;
        try {
            token = SSOHelper.getSSOToken(request);
        } catch (Exception e) {
            return true;
        }
        if (token == null || token.getId() == null) {
            return true;
        }
        Long uid;
        try {
            uid = Long.valueOf(token.getId());
        } catch (Exception e) {
            return true;
        }
        long now = System.currentTimeMillis();
        Long last = lastTouch.get(uid);
        if (last != null && now - last < TOUCH_INTERVAL_MS) {
            return true;
        }
        lastTouch.put(uid, now);
        try {
            authSessionService.touchByUser(uid);
        } catch (Exception e) {
            log.warn("会话续期失败 userId={}：{}", uid, e.getMessage());
        }
        return true;
    }
}
