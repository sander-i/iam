// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.gitee.sandero.iam.common.entity.IamRoleResource;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * iam_role_resource
 */
public interface IamRoleResourceMapper extends BaseMapper<IamRoleResource> {

    /**
     * 查询指定平台+角色的有效资源 id 集合（绕过租户拦截器，供平台资源同步等跨平台读取使用）。
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT resource_id FROM iam_role_resource " +
            "WHERE platform_id = #{platformId} AND role_id = #{roleId} AND delete_time IS NULL")
    List<Long> selectResourceIdsNoTenant(@Param("platformId") Long platformId,
                                         @Param("roleId") Long roleId);
}
