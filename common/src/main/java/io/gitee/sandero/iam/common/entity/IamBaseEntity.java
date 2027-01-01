// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.entity;

import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IAM 数据域公共审计字段基类（软删语义：delete_time IS NULL 有效）。
 * <p>MyBatis-Plus @TableLogic 配置基于 delete_time IS NULL（见 MybatisPlusConfig）。</p>
 */
@Data
public class IamBaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 逻辑删除时间：NULL=有效，now()=已软删
     */
    @TableLogic(value = "null", delval = "now()")
    private LocalDateTime deleteTime;

}
