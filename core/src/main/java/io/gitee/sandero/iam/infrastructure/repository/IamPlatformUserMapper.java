// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.gitee.sandero.iam.common.entity.IamPlatformUser;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * iam_platform_user
 */
public interface IamPlatformUserMapper extends BaseMapper<IamPlatformUser> {

    /**
     * 统计用户在指定平台的有效关系（绕过租户拦截器，供平台访问校验的引导期查询使用）。
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT COUNT(*) FROM iam_platform_user " +
            "WHERE platform_id = #{platformId} AND user_id = #{userId} " +
            "AND status = 1 AND delete_time IS NULL")
    Long countActiveAccess(@Param("platformId") Long platformId, @Param("userId") Long userId);

    /** 平台下有效用户 id 集合（跨平台，绕过租户）。 */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT user_id FROM iam_platform_user WHERE platform_id = #{platformId} AND delete_time IS NULL ORDER BY id")
    List<Long> selectUserIdsByPlatform(@Param("platformId") Long platformId);

    /** 用户所属平台 id 集合（跨平台，绕过租户）。 */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT platform_id FROM iam_platform_user WHERE user_id = #{userId} AND delete_time IS NULL ORDER BY id")
    List<Long> selectPlatformIdsByUser(@Param("userId") Long userId);

    /** 软删用户在指定平台的关系（跨平台，绕过租户）。 */
    @InterceptorIgnore(tenantLine = "true")
    @Update("UPDATE iam_platform_user SET status=0, empower=0, delete_time=NOW() " +
            "WHERE platform_id=#{platformId} AND user_id=#{userId} AND delete_time IS NULL")
    int softDeleteByPlatformAndUser(@Param("platformId") Long platformId, @Param("userId") Long userId);
}
