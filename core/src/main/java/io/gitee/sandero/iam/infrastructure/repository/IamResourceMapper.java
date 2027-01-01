// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.gitee.sandero.iam.common.entity.IamResource;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * iam_resource
 */
public interface IamResourceMapper extends BaseMapper<IamResource> {

    /**
     * 查询用户在指定平台的权限码集合（user_role -> role_resource -> resource）。
     */
    @Select("SELECT DISTINCT r.code FROM iam_resource r " +
            "JOIN iam_role_resource rr ON rr.resource_id = r.id " +
            "JOIN iam_user_role ur ON ur.role_id = rr.role_id " +
            "JOIN iam_role ro ON ro.id = ur.role_id " +
            "WHERE ur.user_id = #{userId} AND ur.platform_id = #{platformId} " +
            "AND rr.platform_id = #{platformId} AND r.platform_id = #{platformId} " +
            "AND ro.platform_id = #{platformId} " +
            "AND r.type IN (2,3,4,5) AND r.status = 1 AND ro.status = 1 " +
            "AND ur.delete_time IS NULL AND rr.delete_time IS NULL AND r.delete_time IS NULL " +
            "AND ro.delete_time IS NULL")
    List<String> selectPermissionCodes(@Param("userId") Long userId,
                                       @Param("platformId") Long platformId);

    /**
     * 「全部平台」视图（platformId=null，仅超管）：跨平台聚合该用户的权限码。
     * 与 {@link #selectPermissionCodes} 等价，但以 ur.platform_id = rr.platform_id = r.platform_id 自对齐，
     * 不再由外部传入单一 platformId（对应设计 §5「ALL 视图聚合只读」）。
     */
    @Select("SELECT DISTINCT r.code FROM iam_resource r " +
            "JOIN iam_role_resource rr ON rr.resource_id = r.id " +
            "JOIN iam_user_role ur ON ur.role_id = rr.role_id " +
            "JOIN iam_role ro ON ro.id = ur.role_id " +
            "WHERE ur.user_id = #{userId} " +
            "AND rr.platform_id = ur.platform_id AND r.platform_id = ur.platform_id " +
            "AND ro.platform_id = ur.platform_id " +
            "AND r.type IN (2,3,4,5) AND r.status = 1 AND ro.status = 1 " +
            "AND ur.delete_time IS NULL AND rr.delete_time IS NULL AND r.delete_time IS NULL " +
            "AND ro.delete_time IS NULL")
    List<String> selectPermissionCodesAllPlatforms(@Param("userId") Long userId);

    /**
     * 按平台查询有效资源（绕过租户拦截器，用于资源同步等跨平台管理场景）。
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM iam_resource WHERE platform_id = #{platformId} AND delete_time IS NULL ORDER BY sort ASC")
    List<IamResource> selectByPlatformNoTenant(@Param("platformId") Long platformId);
}
