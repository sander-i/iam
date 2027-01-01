// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.gitee.sandero.iam.common.entity.IamPlatform;
import io.gitee.sandero.iam.domain.service.IamPlatformService;
import io.gitee.sandero.iam.infrastructure.repository.IamPlatformMapper;
import io.gitee.sandero.iam.infrastructure.security.SecurityUtils;
import org.springframework.stereotype.Service;
import org.tools.bedrock.exception.BusinessException;

import java.util.List;

/**
 * 平台域服务实现。
 */
@Service
public class IamPlatformServiceImpl extends ServiceImpl<IamPlatformMapper, IamPlatform>
        implements IamPlatformService {

    @Override
    public IamPlatform getByCode(String code) {
        return lambdaQuery()
                .eq(IamPlatform::getCode, code)
                .isNull(IamPlatform::getDeleteTime)
                .one();
    }

    @Override
    public Long requireIdByCode(String code) {
        IamPlatform platform = getByCode(code);
        if (platform == null) {
            throw new BusinessException("平台不存在: " + code);
        }
        if (!Integer.valueOf(1).equals(platform.getStatus())) {
            throw new BusinessException("平台已停用: " + code);
        }
        return platform.getId();
    }

    @Override
    public List<IamPlatform> listAccessible(Long userId) {
        if (userId == null) {
            return java.util.Collections.emptyList();
        }
        if (SecurityUtils.isSuperAdmin()) {
            return lambdaQuery()
                    .eq(IamPlatform::getStatus, 1)
                    .isNull(IamPlatform::getDeleteTime)
                    .list();
        }
        return baseMapper.selectAccessible(userId);
    }

    @Override
    public IamPlatform getConsolePlatform() {
        return lambdaQuery()
                .eq(IamPlatform::getType, 1)
                .eq(IamPlatform::getStatus, 1)
                .isNull(IamPlatform::getDeleteTime)
                .orderByAsc(IamPlatform::getId)
                .last("LIMIT 1")
                .one();
    }
}