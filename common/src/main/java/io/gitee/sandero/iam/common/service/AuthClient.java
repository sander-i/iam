// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.service;

import io.gitee.sandero.iam.common.dto.UserProfileDTO;
import io.gitee.sandero.iam.common.dto.request.auth.LoginReq;
import io.gitee.sandero.iam.common.dto.request.auth.RegisterReq;
import io.gitee.sandero.iam.common.dto.request.auth.ResetPasswordReq;
import jakarta.validation.Valid;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.tools.bedrock.http.resp.R;
import org.tools.bedrock.http.resp.RR;

/**
 * <p>
 * 授权接口
 * </p>
 *
 * @author sander 2025/05/29
 */
@FeignClient(value = "iam", path = "/iam/api/v1/auth", contextId = "v1/auth", url = "${iam.url:}")
public interface AuthClient {

    /**
     * 用户凭证验证接口
     *
     * @param request 认证请求参数
     * @return 统一响应格式（脱敏后的用户信息）
     */
    @PostMapping("/validate-credentials")
    R<UserProfileDTO> validateCredentials(@RequestBody @Valid LoginReq request);

    /**
     * 用户注册接口
     *
     * @param request 注册请求参数
     * @return 统一响应格式（脱敏后的用户信息）
     */
    @PostMapping("/register")
    R<UserProfileDTO> register(@RequestBody @Valid RegisterReq request);

    /**
     * 重置密码（弱校验：手机号/邮箱任一匹配）。
     */
    @PostMapping("/reset-password")
    RR resetPassword(@RequestBody @Valid ResetPasswordReq request);

}
