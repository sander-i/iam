// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

/**
 * iam_account
 */
@EqualsAndHashCode(callSuper = true)
@Data
@TableName("iam_account")
public class IamAccount extends IamBaseEntity {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    private Long id;

    /**
     * iam_user.id
     */
    private Long userId;

    /**
     * iam_platform.id
     */
    private Long platformId;

    /**
     * 该平台内登录名
     */
    private String accountName;

    /**
     * BCrypt密文;NULL=仅SSO登录
     */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @ToString.Exclude
    private String password;

    /**
     * 状态
     */
    private Integer status;

    /**
     * 最后登录时间
     */
    private LocalDateTime lastLoginTime;

    /**
     * 最后登录IP
     */
    private String lastLoginIp;

    /**
     * 关联用户姓名（非表字段，列表回填）
     */
    @TableField(exist = false)
    private String userName;
}
