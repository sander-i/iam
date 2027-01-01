// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.config;

import com.baomidou.kisso.web.interceptor.SSOSpringInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC 配置。
 * 说明：旧 Kisso @Permission 授权（SSOAuthorization + SSOPermissionInterceptor）已下线，
 * 由 @RequiresPermission + PermissionAspect 替代（docs/iam-refactor.md §4.4）。
 */
@SpringBootConfiguration
@RequiredArgsConstructor
public class WebConfigurer implements WebMvcConfigurer {

    private final AdminAccessInterceptor adminAccessInterceptor;

    private final SessionTouchInterceptor sessionTouchInterceptor;

    private static final long MEX_AGE = 24 * 60 * 60;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // SSO 登录拦截器（Kisso 登录态）
        SSOSpringInterceptor ssoInterceptor = new SSOSpringInterceptor();
        ssoInterceptor.setHandlerInterceptor(new LoginHandlerInterceptor());
        registry.addInterceptor(ssoInterceptor)
                .addPathPatterns("/**");
        // 管理端准入：非管理账号直接拒绝（公开端点由 @LoginIgnore 跳过）
        registry.addInterceptor(adminAccessInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns("/error", "/actuator/**", "/favicon.ico");
        // 会话续期：必须独立注册。AdminAccessInterceptor 对 @LoginIgnore 端点直接放行，
        // 而首页看板接口全部是 @LoginIgnore，挂在它上面永远不会续期
        registry.addInterceptor(sessionTouchInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns("/error", "/actuator/**", "/favicon.ico");
    }

    @Override
    public void addCorsMappings(CorsRegistry corsRegistry) {
        /**
         * 所有请求都允许跨域，使用这种配置就不需要
         * 在interceptor中配置header了
         */
        corsRegistry.addMapping("/**")
                .allowCredentials(true)
                .allowedOriginPatterns("*")
                .allowedMethods("POST", "GET", "PUT", "OPTIONS", "DELETE")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(MEX_AGE);
    }

}
