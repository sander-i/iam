// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.mq;

import lombok.Data;

import java.io.Serializable;

/**
 * 认证/业务事件（§9.7）。eventType：AUTH_LOGIN / AUTH_LOGOUT / AUTH_HEARTBEAT / BIZ_USAGE。
 */
@Data
public class AuthEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String AUTH_LOGIN = "AUTH_LOGIN";
    public static final String AUTH_LOGOUT = "AUTH_LOGOUT";
    public static final String AUTH_HEARTBEAT = "AUTH_HEARTBEAT";
    public static final String BIZ_USAGE = "BIZ_USAGE";

    private String eventId;
    private String eventType;
    private Long platformId;
    private Long userId;
    private Long accountId;
    private String sessionId;
    private Long occurredAt;
    private String result;
    private String ip;
    private String device;
    private Long durationSeconds;
    /** BIZ_USAGE 指标名，如 order.count */
    private String metric;
    /** BIZ_USAGE 业务载荷(JSON 字符串) */
    private String payload;
}
