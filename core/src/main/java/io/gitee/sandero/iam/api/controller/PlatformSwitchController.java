// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.controller;

import lombok.RequiredArgsConstructor;
import io.gitee.sandero.iam.common.entity.IamPlatform;
import io.gitee.sandero.iam.common.vo.PlatformAccessibleVO;
import io.gitee.sandero.iam.domain.service.IamPlatformService;
import io.gitee.sandero.iam.domain.service.PlatformUserService;
import io.gitee.sandero.iam.infrastructure.context.PlatformContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.tools.bedrock.http.resp.R;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 平台切换器接口（§3）。
 */
@RestController
@RequestMapping("/api/v1/platform")
@RequiredArgsConstructor
public class PlatformSwitchController {

    private final IamPlatformService iamPlatformService;
    private final PlatformUserService platformUserService;

    @GetMapping("/accessible")
    public R<ArrayList<PlatformAccessibleVO>> accessible() {
        Long userId = PlatformContextHolder.userId();
        List<IamPlatform> list = iamPlatformService.listAccessible(userId);
        List<PlatformAccessibleVO> vos = list.stream().map(p -> {
            PlatformAccessibleVO vo = new PlatformAccessibleVO();
            vo.setId(p.getId());
            vo.setCode(p.getCode());
            vo.setName(p.getName());
            vo.setConsole(Integer.valueOf(1).equals(p.getType()));
            return vo;
        }).collect(Collectors.toList());
        return R.ok(new ArrayList<>(vos));
    }

    @PostMapping("/switch")
    public R<Boolean> switchPlatform(@RequestHeader("X-Platform-Id") String platformId) {
        // 切换前置校验：普通用户校验目标平台访问权（超管 ALL 已在过滤器校验）
        if (!PlatformContextHolder.isSuperAdmin()) {
            Long pid;
            try {
                pid = Long.parseLong(platformId);
            } catch (NumberFormatException e) {
                return R.fail("X-Platform-Id 非法");
            }
            platformUserService.checkAccess(PlatformContextHolder.userId(), pid);
        }
        return R.ok(true);
    }
}
