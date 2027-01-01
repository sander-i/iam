// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * stat_event_dedup
 */
@Data
@TableName("stat_event_dedup")
public class StatEventDedup {

    private static final long serialVersionUID = 1L;

    /**
     * 事件ID
     */
    private String eventId;

    /**
     * 消费组
     */
    private String consumerGroup;

    /**
     * 处理时间
     */
    private LocalDateTime processedAt;
}
