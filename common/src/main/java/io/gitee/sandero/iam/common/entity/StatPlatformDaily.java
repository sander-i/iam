// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * stat_platform_daily
 */
@Data
@TableName("stat_platform_daily")
public class StatPlatformDaily {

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
     * 统计日
     */
    private LocalDate statDate;

    /**
     * 日活跃用户数
     */
    private Integer activeUsers;

    /**
     * 新增用户数
     */
    private Integer newUsers;

    /**
     * 登录次数
     */
    private Integer loginCount;

    /**
     * 登录失败次数
     */
    private Integer loginFailCount;

    /**
     * 登录失败率(%)
     */
    private BigDecimal loginFailRate;

    /**
     * 在线峰值
     */
    private Integer onlinePeak;

    /**
     * 在线均值
     */
    private BigDecimal onlineAvg;

    /**
     * 会话总数
     */
    private Integer sessionCount;

    /**
     * 平均会话时长(秒)
     */
    private BigDecimal avgSessionSeconds;

    /**
     * 会话总时长(秒)
     */
    private Long totalSessionSeconds;

    /**
     * 平台已硬删标记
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
