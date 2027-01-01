// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.gitee.sandero.iam.common.entity.IamOrg;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * iam_org
 */
public interface IamOrgMapper extends BaseMapper<IamOrg> {

    /**
     * 组织子树（含自身）id 集合；递归 CTE，绕过租户拦截器。
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("WITH RECURSIVE sub AS (" +
            "  SELECT id FROM iam_org WHERE platform_id = #{platformId} AND id = #{orgId} AND delete_time IS NULL " +
            "  UNION ALL " +
            "  SELECT o.id FROM iam_org o JOIN sub s ON o.parent_id = s.id " +
            "  WHERE o.platform_id = #{platformId} AND o.delete_time IS NULL" +
            ") SELECT id FROM sub")
    List<Long> selectSubtreeIds(@Param("platformId") Long platformId, @Param("orgId") Long orgId);
}
