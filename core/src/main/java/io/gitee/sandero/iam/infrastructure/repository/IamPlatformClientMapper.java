// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.gitee.sandero.iam.common.entity.IamPlatformClient;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * iam_platform_client
 */
public interface IamPlatformClientMapper extends BaseMapper<IamPlatformClient> {

    /**
     * 全量客户端（跨平台，绕过租户拦截器，供 SSO CORS 白名单等内部查询）。
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM iam_platform_client WHERE delete_time IS NULL")
    List<IamPlatformClient> selectAll();

    /**
     * 按 client_id 查询（跨平台，绕过租户拦截器，供 SSO 内部接口拉取）。
     * client_id 全局唯一，不能按 platform_id 过滤（内部接口无平台上下文）。
     */
    @InterceptorIgnore(tenantLine = "true")
    @Select("SELECT * FROM iam_platform_client WHERE client_id = #{clientId} AND delete_time IS NULL")
    IamPlatformClient selectByClientId(@Param("clientId") String clientId);
}
