// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.gitee.sandero.iam.common.entity.IamPlatform;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * iam_platform
 */
public interface IamPlatformMapper extends BaseMapper<IamPlatform> {

    /**
     * 查询用户可访问的平台列表（跨平台查询，绕过租户拦截器）。
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT p.* FROM iam_platform p JOIN iam_platform_user pu ON pu.platform_id = p.id " +
            "WHERE pu.user_id = #{userId} AND pu.status = 1 AND pu.delete_time IS NULL " +
            "AND p.status = 1 AND p.delete_time IS NULL")
    List<IamPlatform> selectAccessible(@Param("userId") Long userId);
}
