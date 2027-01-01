// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.dto;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 会话区间 DTO（甘特图数据源）：一次会话在时间轴上的 [start, end) 区间。
 */
@Data
public class SessionIntervalDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用户ID */
    private Long userId;

    /** 会话唯一标识 */
    private String sessionId;

    /** 设备（web/android/ios/macos） */
    private String device;

    /** 客户端 IP */
    private String ip;

    /** 区间起点（登录时间，跨午夜会话已截断到当日 00:00） */
    private LocalDateTime start;

    /** 区间终点（登出时间 ?? 最后活跃 ?? 过期时间，截断到当日 23:59:59；在线中=当前时间） */
    private LocalDateTime end;

    /** active=在线中 logout=已登出 expired=已过期/失效 */
    private String status;
}
