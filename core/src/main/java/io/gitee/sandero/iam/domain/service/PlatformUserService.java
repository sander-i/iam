// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service;

import java.util.List;

/**
 * 平台-用户关系域服务（iam_platform_user）。
 */
public interface PlatformUserService {

    void checkAccess(Long userId, Long platformId);

    /**
     * 用户在平台内的所属组织 id（用于 data_scope=3）。
     */
    Long getOrgId(Long userId, Long platformId);

    /** 设置用户在平台内的所属组织。 */
    void updateOrgId(Long userId, Long platformId, Long orgId);

    /**
     * OAuth 是否已授权该平台（empower=1）。
     */
    boolean isAuthorized(Long userId, Long platformId);

    /**
     * 记录授权（幂等，empower=1）。
     */
    void authorize(Long userId, Long platformId);

    /**
     * 撤销授权（empower=0，保留记录）。
     */
    void revoke(Long userId, Long platformId);

    /** 平台下有效用户 id 集合（跨平台）。 */
    List<Long> listUserIds(Long platformId);

    /** 用户所属平台 id 集合（跨平台）。 */
    List<Long> listPlatformIds(Long userId);

    /** 将用户加入平台（幂等，已存在则跳过）。 */
    void addUser(Long platformId, Long userId);

    /** 将用户移出平台（软删）。 */
    void removeUser(Long platformId, Long userId);
}
