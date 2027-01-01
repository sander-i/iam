// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.gitee.sandero.iam.common.entity.StatEventDedup;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * stat_event_dedup
 */
public interface StatEventDedupMapper extends BaseMapper<StatEventDedup> {

    /**
     * 幂等插入去重记录（INSERT IGNORE：主键冲突时返回 0 而不抛异常）。
     * 返回 1 表示首次消费，0 表示已消费过。
     * 用 IGNORE 而非捕获异常，是为了在事务内不触发 rollback-only 标记。
     */
    @Insert("INSERT IGNORE INTO stat_event_dedup (event_id, consumer_group) " +
            "VALUES (#{eventId}, #{consumerGroup})")
    int insertIgnore(@Param("eventId") String eventId, @Param("consumerGroup") String consumerGroup);

    /**
     * 清理过期去重记录（§11：保留 7 天覆盖 MQ 重投窗口，分批删除）。
     */
    @Delete("DELETE FROM stat_event_dedup WHERE processed_at < #{threshold} LIMIT 5000")
    int deleteExpired(@Param("threshold") LocalDateTime threshold);
}
