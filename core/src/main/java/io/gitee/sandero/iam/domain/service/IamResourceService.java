// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.gitee.sandero.iam.common.entity.IamResource;

import java.util.List;

/**
 * 资源域服务（iam_resource：菜单/按钮/API/数据权限）。
 */
public interface IamResourceService extends IService<IamResource> {

    /**
     * 平台下全部有效资源。
     */
    List<IamResource> listByPlatform(Long platformId);

    /**
     * 平台下菜单/目录（type IN (1,2)，可见）。
     */
    List<IamResource> listMenus(Long platformId);
}
