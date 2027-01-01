// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.gitee.sandero.iam.common.entity.IamUser;
import io.gitee.sandero.iam.domain.service.IamUserService;
import io.gitee.sandero.iam.infrastructure.repository.IamUserMapper;
import org.springframework.stereotype.Service;

/**
 * 全局用户域服务实现。
 */
@Service
public class IamUserServiceImpl extends ServiceImpl<IamUserMapper, IamUser>
        implements IamUserService {
}
