// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.gitee.sandero.iam.common.entity.IamAccount;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * iam_account
 */
public interface IamAccountMapper extends BaseMapper<IamAccount> {

    /**
     * 按平台+账号名定位账号（绕过租户拦截器，供登录校验等引导期查询使用）。
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM iam_account " +
            "WHERE platform_id = #{platformId} AND account_name = #{accountName} " +
            "AND delete_time IS NULL LIMIT 1")
    IamAccount selectByPlatformAndName(@Param("platformId") Long platformId,
                                       @Param("accountName") String accountName);
}
