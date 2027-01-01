// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.controller;

import com.baomidou.kisso.annotation.LoginIgnore;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 容器健康检查端点（平台契约：ci/project.yaml 的 health = /iam/healthz）。
 * <p>无鉴权、无外部依赖（不查库/不查 Nacos），供容器探活使用。</p>
 */
@RestController
public class HealthController {

    @LoginIgnore
    @GetMapping("/healthz")
    public String healthz() {
        return "ok";
    }
}
