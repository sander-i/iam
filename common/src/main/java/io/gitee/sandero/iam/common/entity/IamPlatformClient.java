// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

/**
 * iam_platform_client
 */
@EqualsAndHashCode(callSuper = true)
@Data
@TableName("iam_platform_client")
public class IamPlatformClient extends IamBaseEntity {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    private Long id;

    /**
     * 所属平台
     */
    private Long platformId;

    /**
     * OAuth2 客户端ID
     */
    private String clientId;

    /**
     * 机密客户端密钥(SHA-256哈希)
     */
    @ToString.Exclude
    private String clientSecret;

    /**
     * 客户端名称
     */
    private String name;

    /**
     * web-bff/web-spa/android/ios/macos
     */
    private String clientType;

    /**
     * 授权回调白名单(JSON)
     */
    private String redirectUris;

    /**
     * 登出回跳白名单(JSON)
     */
    private String postLogoutRedirectUris;

    /**
     * 登出异步通知地址
     */
    private String logoutCallbackUrl;

    /**
     * 授权范围(JSON)
     */
    private String scope;

    /**
     * 登录页定制化(JSON)
     */
    private String loginCustomization;

    /**
     * 1=启用 0=停用
     */
    private Integer status;

    /**
     * 备注
     */
    private String remark;
}
