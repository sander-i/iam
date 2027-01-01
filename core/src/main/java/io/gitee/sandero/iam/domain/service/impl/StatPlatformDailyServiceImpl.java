// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.gitee.sandero.iam.common.entity.StatPlatformDaily;
import io.gitee.sandero.iam.domain.service.StatPlatformDailyService;
import io.gitee.sandero.iam.infrastructure.repository.StatPlatformDailyMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * 平台日聚合域服务实现。
 */
@Service
public class StatPlatformDailyServiceImpl extends ServiceImpl<StatPlatformDailyMapper, StatPlatformDaily>
        implements StatPlatformDailyService {

    @Override
    public StatPlatformDaily getByDate(Long platformId, LocalDate statDate) {
        return lambdaQuery()
                .eq(StatPlatformDaily::getPlatformId, platformId)
                .eq(StatPlatformDaily::getStatDate, statDate)
                .one();
    }

    @Override
    public List<StatPlatformDaily> queryRange(Long platformId, LocalDate from, LocalDate to) {
        return lambdaQuery()
                .eq(StatPlatformDaily::getPlatformId, platformId)
                .ge(from != null, StatPlatformDaily::getStatDate, from)
                .le(to != null, StatPlatformDaily::getStatDate, to)
                .eq(StatPlatformDaily::getPlatformDeleted, 0)
                .orderByAsc(StatPlatformDaily::getStatDate)
                .list();
    }

    @Override
    public StatPlatformDaily getGlobalByDate(LocalDate statDate) {
        List<StatPlatformDaily> rows = lambdaQuery()
                .eq(StatPlatformDaily::getStatDate, statDate)
                .eq(StatPlatformDaily::getPlatformDeleted, 0)
                .list();
        return aggregate(statDate, rows);
    }

    @Override
    public List<StatPlatformDaily> queryGlobalRange(LocalDate from, LocalDate to) {
        List<StatPlatformDaily> rows = lambdaQuery()
                .ge(from != null, StatPlatformDaily::getStatDate, from)
                .le(to != null, StatPlatformDaily::getStatDate, to)
                .eq(StatPlatformDaily::getPlatformDeleted, 0)
                .orderByAsc(StatPlatformDaily::getStatDate)
                .list();
        Map<LocalDate, List<StatPlatformDaily>> byDate = rows.stream()
                .collect(Collectors.groupingBy(StatPlatformDaily::getStatDate, TreeMap::new, Collectors.toList()));
        return byDate.values().stream().map((group) -> aggregate(group.get(0).getStatDate(), group)).toList();
    }

    private StatPlatformDaily aggregate(LocalDate date, List<StatPlatformDaily> rows) {
        StatPlatformDaily g = new StatPlatformDaily();
        g.setPlatformId(0L);
        g.setStatDate(date);
        g.setPlatformDeleted(0);
        int active = 0, newUser = 0, login = 0, fail = 0, peak = 0, sessionCnt = 0;
        long totalSec = 0L;
        for (StatPlatformDaily r : rows) {
            active += nz(r.getActiveUsers());
            newUser += nz(r.getNewUsers());
            login += nz(r.getLoginCount());
            fail += nz(r.getLoginFailCount());
            peak = Math.max(peak, nz(r.getOnlinePeak()));
            sessionCnt += nz(r.getSessionCount());
            totalSec += r.getTotalSessionSeconds() == null ? 0L : r.getTotalSessionSeconds();
        }
        g.setActiveUsers(active);
        g.setNewUsers(newUser);
        g.setLoginCount(login);
        g.setLoginFailCount(fail);
        g.setLoginFailRate(login == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(fail * 100L).divide(BigDecimal.valueOf(login), 2, java.math.RoundingMode.HALF_UP));
        g.setOnlinePeak(peak);
        g.setSessionCount(sessionCnt);
        g.setTotalSessionSeconds(totalSec);
        g.setAvgSessionSeconds(sessionCnt == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(totalSec).divide(BigDecimal.valueOf(sessionCnt), 2, java.math.RoundingMode.HALF_UP));
        return g;
    }

    private int nz(Integer v) {
        return v == null ? 0 : v;
    }
}
