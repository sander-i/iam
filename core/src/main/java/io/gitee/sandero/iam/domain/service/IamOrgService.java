// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.gitee.sandero.iam.common.entity.IamOrg;

import java.util.List;

/**
 * 组织域服务（iam_org）。
 */
public interface IamOrgService extends IService<IamOrg> {

    List<IamOrg> listByPlatform(Long platformId);

    /**
     * 组织子树 id 集合（含自身，用于 data_scope=3 本组织及以下）。
     */
    List<Long> listSubtreeIds(Long platformId, Long orgId);
}
