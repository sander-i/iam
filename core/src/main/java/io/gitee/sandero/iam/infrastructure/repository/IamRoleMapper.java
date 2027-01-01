// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.gitee.sandero.iam.common.entity.IamRole;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * iam_role
 */
public interface IamRoleMapper extends BaseMapper<IamRole> {

    /**
     * 查询用户在指定平台的角色编码集合（绕过租户拦截器，供超管判定等系统级查询使用）。
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT r.code FROM iam_role r JOIN iam_user_role ur ON ur.role_id = r.id " +
            "WHERE ur.user_id = #{userId} AND ur.platform_id = #{platformId} " +
            "AND r.platform_id = #{platformId} AND r.status = 1 " +
            "AND ur.delete_time IS NULL AND r.delete_time IS NULL")
    List<String> selectRoleCodesByUserAndPlatform(@Param("userId") Long userId,
                                                  @Param("platformId") Long platformId);

    /**
     * 查询平台默认角色（绕过租户拦截器，供注册等引导期查询使用）。
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM iam_role " +
            "WHERE platform_id = #{platformId} AND is_default = 1 AND status = 1 " +
            "AND delete_time IS NULL")
    List<IamRole> selectDefaultByPlatform(@Param("platformId") Long platformId);
}
