// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import io.gitee.sandero.iam.common.entity.IamPlatformUser;
import io.gitee.sandero.iam.common.exception.PlatformAccessDeniedException;
import io.gitee.sandero.iam.domain.service.PlatformUserService;
import io.gitee.sandero.iam.infrastructure.repository.IamPlatformUserMapper;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 平台-用户关系域服务实现。
 */
@Service
@RequiredArgsConstructor
public class PlatformUserServiceImpl extends ServiceImpl<IamPlatformUserMapper, IamPlatformUser>
        implements PlatformUserService {

    @Override
    public void checkAccess(Long userId, Long platformId) {
        Long count = baseMapper.countActiveAccess(platformId, userId);
        if (count == null || count <= 0L) {
            throw new PlatformAccessDeniedException("无权访问该平台，请切换平台");
        }
    }

    @Override
    public Long getOrgId(Long userId, Long platformId) {
        IamPlatformUser pu = lambdaQuery()
                .eq(IamPlatformUser::getPlatformId, platformId)
                .eq(IamPlatformUser::getUserId, userId)
                .isNull(IamPlatformUser::getDeleteTime)
                .one();
        return pu == null ? null : pu.getOrgId();
    }

    @Override
    public void updateOrgId(Long userId, Long platformId, Long orgId) {
        lambdaUpdate()
                .eq(IamPlatformUser::getPlatformId, platformId)
                .eq(IamPlatformUser::getUserId, userId)
                .isNull(IamPlatformUser::getDeleteTime)
                .set(orgId == null, IamPlatformUser::getOrgId, null)
                .set(orgId != null, IamPlatformUser::getOrgId, orgId)
                .update();
    }

    @Override
    public boolean isAuthorized(Long userId, Long platformId) {
        IamPlatformUser pu = lambdaQuery()
                .eq(IamPlatformUser::getPlatformId, platformId)
                .eq(IamPlatformUser::getUserId, userId)
                .isNull(IamPlatformUser::getDeleteTime)
                .one();
        return pu != null && Integer.valueOf(1).equals(pu.getEmpower());
    }

    @Override
    public void authorize(Long userId, Long platformId) {
        lambdaUpdate()
                .eq(IamPlatformUser::getPlatformId, platformId)
                .eq(IamPlatformUser::getUserId, userId)
                .isNull(IamPlatformUser::getDeleteTime)
                .set(IamPlatformUser::getEmpower, 1)
                .update();
    }

    @Override
    public void revoke(Long userId, Long platformId) {
        lambdaUpdate()
                .eq(IamPlatformUser::getPlatformId, platformId)
                .eq(IamPlatformUser::getUserId, userId)
                .isNull(IamPlatformUser::getDeleteTime)
                .set(IamPlatformUser::getEmpower, 0)
                .update();
    }

    @Override
    public List<Long> listUserIds(Long platformId) {
        List<Long> ids = baseMapper.selectUserIdsByPlatform(platformId);
        return ids == null ? java.util.Collections.emptyList() : ids;
    }

    @Override
    public List<Long> listPlatformIds(Long userId) {
        List<Long> ids = baseMapper.selectPlatformIdsByUser(userId);
        return ids == null ? java.util.Collections.emptyList() : ids;
    }

    @Override
    public void addUser(Long platformId, Long userId) {
        Long count = baseMapper.countActiveAccess(platformId, userId);
        if (count != null && count > 0L) {
            return; // 已存在
        }
        IamPlatformUser pu = new IamPlatformUser();
        pu.setPlatformId(platformId);
        pu.setUserId(userId);
        pu.setStatus(1);
        pu.setEmpower(1);
        save(pu);
    }

    @Override
    public void removeUser(Long platformId, Long userId) {
        baseMapper.softDeleteByPlatformAndUser(platformId, userId);
    }
}
