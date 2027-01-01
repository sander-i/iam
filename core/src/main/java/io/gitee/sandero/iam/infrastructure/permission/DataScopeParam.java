// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.permission;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 数据权限条件参数。由 DataScopeAspect 计算后作为方法参数注入，Mapper XML 用 &lt;if&gt; 拼接。
 */
@Data
public class DataScopeParam implements Serializable {

    private static final long serialVersionUID = 1L;

    /** data_scope=1 全部（不加条件） */
    private boolean all;

    /** data_scope=4 本人：user_id = 当前用户 */
    private Long selfUserId;

    /** data_scope=3 本组织及以下 / data_scope=5 自定义：组织 id 集合 */
    private List<Long> orgIds;
}
