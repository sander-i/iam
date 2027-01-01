// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * auth_session
 */
@Data
@TableName("auth_session")
public class AuthSession implements Serializable {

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
     * iam_user.id
     */
    private Long userId;

    /**
     * iam_account.id
     */
    private Long accountId;

    /**
     * 会话唯一标识
     */
    private String sessionId;

    /**
     * 登录时间
     */
    private LocalDateTime loginTime;

    /**
     * 最后活跃时间
     */
    private LocalDateTime lastActiveTime;

    /**
     * 过期时间
     */
    private LocalDateTime expireTime;

    /**
     * 登出/失效时间
     */
    private LocalDateTime logoutTime;

    /**
     * 1=在线 0=已登出/失效
     */
    private Integer status;

    /**
     * 会话时长(秒)
     */
    private Integer durationSeconds;

    /**
     * 0=主动 1=空闲超时 2=被踢 3=过期
     */
    private Integer logoutType;

    /**
     * IP
     */
    private String ip;

    /**
     * User-Agent
     */
    private String userAgent;

    /**
     * web/android/ios/macos
     */
    private String device;

    /**
     * 平台已硬删标记;0=正常 1=平台已删
     */
    private Integer platformDeleted;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
}
