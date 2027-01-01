// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import io.gitee.sandero.iam.common.entity.IamRole;
import io.gitee.sandero.iam.domain.service.IamRoleService;
import io.gitee.sandero.iam.infrastructure.repository.IamRoleMapper;
import org.springframework.stereotype.Service;
import org.tools.bedrock.exception.BusinessException;

import java.util.List;

/**
 * 角色域服务实现。
 */
@Slf4j
@Service
public class IamRoleServiceImpl extends ServiceImpl<IamRoleMapper, IamRole>
        implements IamRoleService {

    @Override
    public IamRole requireDefault(Long platformId) {
        List<IamRole> defaults = baseMapper.selectDefaultByPlatform(platformId);
        if (defaults == null || defaults.isEmpty()) {
            throw new BusinessException("平台未配置默认角色，注册失败");
        }
        if (defaults.size() > 1) {
            log.warn("平台 {} 存在多个默认角色，取第一个 roleId={}", platformId, defaults.get(0).getId());
        }
        IamRole def = defaults.get(0);
        Integer scope = def.getDataScope();
        if (scope != null && (scope == 1 || scope == 5)) {
            log.warn("默认角色 data_scope 越权({})，拒绝注册 platformId={} roleId={}", scope, platformId, def.getId());
            throw new BusinessException("默认角色权限范围配置异常，注册失败");
        }
        return def;
    }
}
