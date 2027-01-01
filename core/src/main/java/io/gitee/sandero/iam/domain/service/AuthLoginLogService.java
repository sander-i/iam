// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.gitee.sandero.iam.common.entity.AuthLoginLog;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 认证登录日志域服务（auth_login_log）。
 * platformId=null 表示全平台（ALL 视图），不做平台过滤。
 */
public interface AuthLoginLogService extends IService<AuthLoginLog> {

    void record(AuthLoginLog log);

    List<AuthLoginLog> queryRange(Long platformId, LocalDateTime from, LocalDateTime to);

    /** 区间内登录次数 / 失败次数（result=1 成功 / 0 失败）。 */
    long[] countSuccessFail(Long platformId, LocalDateTime from, LocalDateTime to);

    /** 区间内每日 [成功次数, 失败次数]，无数据的日期补 0。 */
    Map<LocalDate, long[]> countDaily(Long platformId, LocalDate from, LocalDate to);
}