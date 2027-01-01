// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * iam_user
 */
@Data
@TableName("iam_user")
public class IamUser implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键
     */
    private Long id;

    /**
     * 全局用户编号/工号
     */
    private String userNo;

    /**
     * 姓名
     */
    private String realName;

    /**
     * 手机
     */
    private String mobile;

    /**
     * 邮箱
     */
    private String email;

    /**
     * 头像
     */
    private String avatar;

    /**
     * 1=启用 0=禁用
     */
    private Integer status;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 软删标记;user_no禁止复用,软删不参与唯一键（0=有效 1=已删，@TableLogic 自动过滤）
     */
    @TableLogic
    private Integer deleted;

    /** 所属组织（iam_platform_user.orgId 透传，非本表字段） */
    @TableField(exist = false)
    private Long orgId;
}
