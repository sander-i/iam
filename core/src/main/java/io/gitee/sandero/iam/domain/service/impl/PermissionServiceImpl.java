// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import io.gitee.sandero.iam.domain.service.PermissionService;
import io.gitee.sandero.iam.infrastructure.repository.IamResourceMapper;
import io.gitee.sandero.iam.infrastructure.util.RedisUtil;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 权限码查询实现（§4.4）：Redis 缓存 iam:perm:{userId}:{platformId}，TTL=300s 兜底；
 * 授权变更时由事件/调用方删除缓存键。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PermissionServiceImpl implements PermissionService {

    private static final long TTL_SECONDS = 300L;

    private final IamResourceMapper iamResourceMapper;
    private final RedisUtil redisUtil;

    @Override
    public Set<String> loadUserPermissions(Long userId, Long platformId) {
        if (userId == null) {
            return Collections.emptySet();
        }
        // platformId == null 即「全部平台」视图（仅超管，PlatformContext.platformId=null）：
        // 设计 §5「ALL 视图聚合只读」，按 ur/rr/r 的 platform_id 自对齐做跨平台聚合，
        // 不做单一平台过滤（原实现在此直接返回空集，导致 ALL 视图下前端按钮权限全空）。
        // 该视图无平台维度、无法复用 iam:perm:{userId}:{platformId} 缓存键，直接回源 DB。
        if (platformId == null) {
            List<String> all = iamResourceMapper.selectPermissionCodesAllPlatforms(userId);
            return all == null || all.isEmpty() ? Collections.emptySet() : new HashSet<>(all);
        }
        String key = "iam:perm:" + userId + ":" + platformId;
        try {
            Set<String> cached = redisUtil.sMembers(key);
            if (cached != null && !cached.isEmpty()) {
                return cached;
            }
        } catch (Exception e) {
            log.warn("读取权限缓存失败，回源 DB：{}", e.getMessage());
        }
        List<String> codes = iamResourceMapper.selectPermissionCodes(userId, platformId);
        Set<String> result = codes == null || codes.isEmpty() ? Collections.emptySet() : new HashSet<>(codes);
        if (!result.isEmpty()) {
            try {
                redisUtil.sAdd(key, result);
                redisUtil.expire(key, TTL_SECONDS);
            } catch (Exception e) {
                log.warn("写权限缓存失败：{}", e.getMessage());
            }
        }
        return result;
    }

    @Override
    public void refresh(Long userId, Long platformId) {
        if (userId == null || platformId == null) {
            return;
        }
        try {
            redisUtil.delete("iam:perm:" + userId + ":" + platformId);
        } catch (Exception e) {
            log.warn("清除权限缓存失败 userId={} platformId={}：{}", userId, platformId, e.getMessage());
        }
    }
}
