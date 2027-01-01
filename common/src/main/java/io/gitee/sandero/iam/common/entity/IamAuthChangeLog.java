// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * iam_auth_change_log
 */
@Data
@TableName("iam_auth_change_log")
public class IamAuthChangeLog {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    private Long id;

    /**
     * 平台ID
     */
    private Long platformId;

    /**
     * 操作人ID
     */
    private Long operatorId;

    /**
     * user/role/resource
     */
    private String targetType;

    /**
     * 目标ID
     */
    private Long targetId;

    /**
     * grant/revoke
     */
    private String changeType;

    /**
     * 变更前(JSON)
     */
    private String beforeJson;

    /**
     * 变更后(JSON)
     */
    private String afterJson;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}
