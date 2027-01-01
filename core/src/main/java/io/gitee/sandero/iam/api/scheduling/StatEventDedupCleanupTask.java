// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.scheduling;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import io.gitee.sandero.iam.infrastructure.repository.StatEventDedupMapper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * stat_event_dedup 清理（§11）：保留 7 天，每天分批 DELETE。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StatEventDedupCleanupTask {

    private final StatEventDedupMapper statEventDedupMapper;

    @Scheduled(fixedDelay = 24 * 60 * 60 * 1000)
    public void cleanup() {
        int total = 0;
        int deleted;
        do {
            try {
                deleted = statEventDedupMapper.deleteExpired(LocalDateTime.now().minusDays(7));
                total += deleted;
            } catch (Exception e) {
                log.warn("清理 stat_event_dedup 失败：{}", e.getMessage());
                return;
            }
        } while (deleted >= 5000);
        if (total > 0) {
            log.info("stat_event_dedup 清理完成：{} 条", total);
        }
    }
}
