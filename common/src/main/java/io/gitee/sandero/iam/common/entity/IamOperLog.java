// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * iam_oper_log
 */
@Data
@TableName("iam_oper_log")
public class IamOperLog {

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
     * 用户ID
     */
    private Long userId;

    /**
     * 模块
     */
    private String module;

    /**
     * 动作
     */
    private String action;

    /**
     * HTTP方法
     */
    private String method;

    /**
     * 路径
     */
    private String path;

    /**
     * 参数(脱敏后)
     */
    private String params;

    /**
     * 结果
     */
    private Integer result;

    /**
     * 耗时(ms)
     */
    private Long costMs;

    /**
     * IP
     */
    private String ip;

    /**
     * 操作时间
     */
    private LocalDateTime operTime;
}
