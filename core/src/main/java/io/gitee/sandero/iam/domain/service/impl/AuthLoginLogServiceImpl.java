// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.gitee.sandero.iam.common.entity.AuthLoginLog;
import io.gitee.sandero.iam.domain.service.AuthLoginLogService;
import io.gitee.sandero.iam.infrastructure.repository.AuthLoginLogMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 认证登录日志域服务实现。
 */
@Service
public class AuthLoginLogServiceImpl extends ServiceImpl<AuthLoginLogMapper, AuthLoginLog>
        implements AuthLoginLogService {

    @Override
    public void record(AuthLoginLog log) {
        if (log.getLoginTime() == null) {
            log.setLoginTime(LocalDateTime.now());
        }
        save(log);
    }

    @Override
    public List<AuthLoginLog> queryRange(Long platformId, LocalDateTime from, LocalDateTime to) {
        return lambdaQuery()
                .eq(platformId != null, AuthLoginLog::getPlatformId, platformId)
                .ge(from != null, AuthLoginLog::getLoginTime, from)
                .le(to != null, AuthLoginLog::getLoginTime, to)
                .eq(AuthLoginLog::getPlatformDeleted, 0)
                .orderByDesc(AuthLoginLog::getLoginTime)
                .list();
    }

    @Override
    public long[] countSuccessFail(Long platformId, LocalDateTime from, LocalDateTime to) {
        long success = lambdaQuery()
                .eq(platformId != null, AuthLoginLog::getPlatformId, platformId)
                .eq(AuthLoginLog::getResult, 1)
                .ge(from != null, AuthLoginLog::getLoginTime, from)
                .le(to != null, AuthLoginLog::getLoginTime, to)
                .eq(AuthLoginLog::getPlatformDeleted, 0)
                .count();
        long fail = lambdaQuery()
                .eq(platformId != null, AuthLoginLog::getPlatformId, platformId)
                .eq(AuthLoginLog::getResult, 0)
                .ge(from != null, AuthLoginLog::getLoginTime, from)
                .le(to != null, AuthLoginLog::getLoginTime, to)
                .eq(AuthLoginLog::getPlatformDeleted, 0)
                .count();
        return new long[]{success, fail};
    }

    @Override
    public Map<LocalDate, long[]> countDaily(Long platformId, LocalDate from, LocalDate to) {
        Map<LocalDate, long[]> result = new TreeMap<>();
        if (from == null || to == null || to.isBefore(from)) {
            return result;
        }
        List<AuthLoginLog> rows = lambdaQuery()
                .select(AuthLoginLog::getLoginTime, AuthLoginLog::getResult)
                .eq(platformId != null, AuthLoginLog::getPlatformId, platformId)
                .eq(AuthLoginLog::getPlatformDeleted, 0)
                .ge(AuthLoginLog::getLoginTime, from.atStartOfDay())
                .lt(AuthLoginLog::getLoginTime, to.plusDays(1).atStartOfDay())
                .list();
        for (AuthLoginLog row : rows) {
            if (row.getLoginTime() == null) {
                continue;
            }
            long[] acc = result.computeIfAbsent(row.getLoginTime().toLocalDate(), k -> new long[2]);
            if (Integer.valueOf(1).equals(row.getResult())) {
                acc[0] += 1;
            } else {
                acc[1] += 1;
            }
        }
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            result.putIfAbsent(d, new long[2]);
        }
        return result;
    }
}