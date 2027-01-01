// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.config;

import com.baomidou.kisso.web.handler.SSOHandlerInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.tools.bedrock.http.HttpEnum;
import org.tools.bedrock.http.HttpResult;
import org.tools.bedrock.http.resp.R;

import java.io.IOException;
import java.io.PrintWriter;

/**
 * <p>
 * 登录处理程序拦截器
 * </p>
 *
 * @author sander 2025/05/29
 */
@Slf4j
public class LoginHandlerInterceptor implements SSOHandlerInterceptor {
    
    /**
     * Ajax 请求 Token 为空或失效时的处理
     */
    @Override
    public boolean preTokenIsNullAjax(HttpServletRequest request, HttpServletResponse response) {
        log.warn("Ajax 请求 Token 失效，IP: {}", request.getRemoteAddr());
        
        // 返回 401 未授权状态码和 JSON 响应
        try {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json;charset=UTF-8");
            
            HttpResult<Object> result = HttpResult.failed(HttpEnum.UNAUTHORIZED);
            String json = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(result);
            
            PrintWriter writer = response.getWriter();
            writer.write(json);
            writer.flush();
            writer.close();
        } catch (IOException e) {
            log.error("写入响应失败", e);
        }
        
        return false; // 阻止继续执行
    }

    /**
     * 普通请求 Token 为空或失效时的处理
     */
    @Override
    public boolean preTokenIsNull(HttpServletRequest request, HttpServletResponse response) {
        log.warn("普通请求 Token 失效，IP: {}", request.getRemoteAddr());
        
        // 对于非 Ajax 请求，可以选择重定向到登录页
        // 这里也返回 401，让前端统一处理
        try {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json;charset=UTF-8");
            
            HttpResult<Object> result = HttpResult.failed(HttpEnum.UNAUTHORIZED);
            String json = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(result);
            
            PrintWriter writer = response.getWriter();
            writer.write(json);
            writer.flush();
            writer.close();
        } catch (IOException e) {
            log.error("写入响应失败", e);
        }
        
        return false; // 阻止继续执行
    }
}
