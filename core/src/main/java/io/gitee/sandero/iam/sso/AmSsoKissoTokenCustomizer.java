// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.sso;

import com.baomidou.kisso.security.token.SSOToken;
import io.gitee.sandero.sso.client.SsoKissoTokenCustomizer;
import io.gitee.sandero.sso.client.SsoUserProfile;
import org.springframework.stereotype.Component;

/**
 * AM 自定义 kisso 令牌内容。
 * issuer 必须保持为「SSO 登录名（account）」而非姓名（realName）：
 * AdminAccessInterceptor.isAdminAccount 按 iam.admin.accounts（账号名）做管理端白名单匹配，
 * SuperAdminResolver 也按账号名做超管白名单匹配。此前用 realName 覆盖 issuer，导致超管账号
 * 切到自建平台时被误判为「非管理账号」→ 403 + X-Am-Denied → 前端跳 /unauthorized。
 * 用户姓名经 SsoUserProfile.name / iam_user.real_name 展示，不写入 token。
 */
@Component
public class AmSsoKissoTokenCustomizer implements SsoKissoTokenCustomizer {

    @Override
    public void customize(SSOToken token, SsoUserProfile profile, Object localUser) {
        if (profile != null && profile.getAccount() != null && !profile.getAccount().isEmpty()) {
            token.setIssuer(profile.getAccount());
        }
    }
}
