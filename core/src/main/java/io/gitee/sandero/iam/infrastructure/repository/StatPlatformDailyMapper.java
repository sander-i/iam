// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.gitee.sandero.iam.common.entity.StatPlatformDaily;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;

/**
 * stat_platform_daily
 */
public interface StatPlatformDailyMapper extends BaseMapper<StatPlatformDaily> {

    /**
     * 原子累加当日指标（upsert）。
     * 首次写入 INSERT，之后 ON DUPLICATE KEY UPDATE 做自增，避免「先查再写」的并发丢失更新与唯一键冲突。
     * 依赖 uk_platform_date(platform_id, stat_date)。
     */
    @Insert("INSERT INTO stat_platform_daily " +
            "(platform_id, stat_date, active_users, new_users, login_count, login_fail_count, " +
            " session_count, total_session_seconds, avg_session_seconds) " +
            "VALUES (#{platformId}, #{statDate}, #{activeUsers}, #{newUsers}, #{loginCount}, #{loginFailCount}, " +
            " #{sessionCount}, #{totalSessionSeconds}, " +
            " CASE WHEN #{sessionCount} = 0 THEN 0.00 " +
            "      ELSE ROUND(#{totalSessionSeconds} / #{sessionCount}, 2) END) " +
            "ON DUPLICATE KEY UPDATE " +
            " active_users = active_users + #{activeUsers}, " +
            " new_users = new_users + #{newUsers}, " +
            " login_count = login_count + #{loginCount}, " +
            " login_fail_count = login_fail_count + #{loginFailCount}, " +
            " session_count = session_count + #{sessionCount}, " +
            " total_session_seconds = total_session_seconds + #{totalSessionSeconds}, " +
            " avg_session_seconds = CASE WHEN session_count = 0 THEN 0.00 " +
            "      ELSE ROUND(total_session_seconds / session_count, 2) END, " +
            " login_fail_rate = CASE WHEN login_count = 0 THEN 0.00 " +
            "      ELSE ROUND(login_fail_count * 100 / login_count, 2) END")
    int increment(@Param("platformId") Long platformId,
                  @Param("statDate") LocalDate statDate,
                  @Param("activeUsers") int activeUsers,
                  @Param("newUsers") int newUsers,
                  @Param("loginCount") int loginCount,
                  @Param("loginFailCount") int loginFailCount,
                  @Param("sessionCount") int sessionCount,
                  @Param("totalSessionSeconds") long totalSessionSeconds);
}
