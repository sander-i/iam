// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.gitee.sandero.iam.common.entity.IamPlatform;

import java.util.List;

/**
 * 平台域服务（iam_platform）。
 */
public interface IamPlatformService extends IService<IamPlatform> {

    IamPlatform getByCode(String code);

    /**
     * 按编码解析平台 ID；不存在/停用即抛业务异常（fail fast）。
     */
    Long requireIdByCode(String code);

    /**
     * 当前用户可访问的平台列表（超管=全部；普通=iam_platform_user）。
     */
    List<IamPlatform> listAccessible(Long userId);

    /** 内置控制台平台（type=1，启用中）；不存在返回 null。 */
    IamPlatform getConsolePlatform();
}