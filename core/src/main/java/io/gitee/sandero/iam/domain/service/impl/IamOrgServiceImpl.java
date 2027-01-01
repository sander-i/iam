// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.gitee.sandero.iam.common.entity.IamOrg;
import io.gitee.sandero.iam.domain.service.IamOrgService;
import io.gitee.sandero.iam.infrastructure.repository.IamOrgMapper;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 组织域服务实现。
 */
@Service
public class IamOrgServiceImpl extends ServiceImpl<IamOrgMapper, IamOrg>
        implements IamOrgService {

    @Override
    public List<IamOrg> listByPlatform(Long platformId) {
        return lambdaQuery()
                .eq(IamOrg::getPlatformId, platformId)
                .isNull(IamOrg::getDeleteTime)
                .orderByAsc(IamOrg::getSort)
                .list();
    }

    @Override
    public List<Long> listSubtreeIds(Long platformId, Long orgId) {
        return baseMapper.selectSubtreeIds(platformId, orgId);
    }
}
