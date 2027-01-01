// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.gitee.sandero.iam.common.entity.StatPlatformDaily;

import java.time.LocalDate;
import java.util.List;

/**
 * 平台日聚合域服务（stat_platform_daily）。
 */
public interface StatPlatformDailyService extends IService<StatPlatformDaily> {

    StatPlatformDaily getByDate(Long platformId, LocalDate statDate);

    List<StatPlatformDaily> queryRange(Long platformId, LocalDate from, LocalDate to);

    /** 全平台聚合（ALL 口径）：把所有平台当日记录汇总为一条 platformId=0 的虚拟行。 */
    StatPlatformDaily getGlobalByDate(LocalDate statDate);

    /** 全平台聚合按日序列：每行 platformId=0，值为各平台汇总。 */
    List<StatPlatformDaily> queryGlobalRange(LocalDate from, LocalDate to);
}
