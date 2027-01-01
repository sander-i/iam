// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.gitee.sandero.iam.common.entity.AuthSession;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 认证会话域服务（auth_session）。
 */
public interface AuthSessionService extends IService<AuthSession> {

    AuthSession getBySessionId(String sessionId);

    /** 在线用户列表：按用户去重，保留最近一条在线会话。 */
    List<AuthSession> listOnline(Long platformId);

    /** 全平台在线用户列表（按用户去重，无平台过滤） */
    List<AuthSession> listOnlineAll();

    /** 在线用户数（status=1 且未过期，按 user_id 去重）；platformId=null 表示全平台。 */
    long countOnlineUsers(Long platformId);

    /** 指定日期活跃用户数（登录或最后活跃落在当日，按 user_id 去重）；platformId=null 表示全平台。 */
    long countActiveUsers(Long platformId, LocalDate date);

    /** 区间内每日活跃用户数（按 user_id 去重）。 */
    Map<LocalDate, Long> queryActiveUsersByDate(Long platformId, LocalDate from, LocalDate to);

    /** 指定日期在线峰值：按用户合并会话区间后取最大并发用户数；platformId=null 表示全平台。 */
    int onlinePeak(Long platformId, LocalDate date);

    /** 指定日期平均会话时长（按当日结束的已结算会话计算）；无数据返回 null。 */
    BigDecimal avgSessionSeconds(Long platformId, LocalDate date);

    /** 区间内每日会话统计：[会话数, 总时长秒]，无数据的日期补 0。 */
    Map<LocalDate, long[]> querySessionDurationByDate(Long platformId, LocalDate from, LocalDate to);

    /**
     * 指定日期有活动的会话区间（login_time 或 last_active_time 落在当日，跨平台无过滤），
     * 供 Dashboard 甘特图使用。
     */
    List<AuthSession> listActiveByDate(LocalDate date);

    /** 指定平台某日有活动的会话区间；platformId=null 表示全平台。 */
    List<AuthSession> listActiveByDate(Long platformId, LocalDate date);

    /**
     * 登出/失效结算：status=0、logout_time、logout_type、duration_seconds。
     *
     * @return 实际更新行数；0 表示已结算或已被心跳续期，调用方据此区分「本次结算」与「重复事件」
     */
    int settle(String sessionId, Integer logoutType);

    /** 登录创建在线会话（auth_session 记录 + Redis 在线集合）。 */
    void createOnLogin(Long platformId, Long userId, String sessionId, String ip, String userAgent);

    /** 过期未结算的在线会话（expire_time < threshold）。 */
    List<AuthSession> listStale(java.time.LocalDateTime threshold);

    /**
     * 会话续期：刷新该用户所有在线会话的 last_active_time 与 expire_time。
     * 登录时 expire_time = 登录时刻 + 30 分钟；若不续期，登录满 30 分钟后
     * 即使用户仍在操作也会掉出在线列表（onlineScope 要求 expire_time > now）。
     */
    void touchByUser(Long userId);
}
