// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * auth_login_log
 */
@Data
@TableName("auth_login_log")
public class AuthLoginLog {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    private Long id;

    /**
     * 所属平台;0=全局/跨平台
     */
    private Long platformId;

    /**
     * 平台编码(冗余)
     */
    private String platformCode;

    /**
     * 用户ID
     */
    private Long userId;

    /**
     * 账号ID
     */
    private Long accountId;

    /**
     * 成功后关联auth_session
     */
    private String sessionId;

    /**
     * 1=密码 2=SSO 3=OAuth 4=扫码
     */
    private Integer loginType;

    /**
     * 1=成功 0=失败
     */
    private Integer result;

    /**
     * 失败原因码
     */
    private String failReason;

    /**
     * IP
     */
    private String ip;

    /**
     * User-Agent
     */
    private String userAgent;

    /**
     * 设备
     */
    private String device;

    /**
     * 平台已硬删标记
     */
    private Integer platformDeleted;

    /**
     * 登录时间
     */
    private LocalDateTime loginTime;
}
