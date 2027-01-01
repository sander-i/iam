// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.vo;

import lombok.Data;

import java.io.Serializable;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 平台导航上下文（菜单树 + 当前用户权限码），供接入平台内部接口一次性拉取。
 */
@Data
public class IamNavigationVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<MenuTreeNode> menus;

    private Set<String> permissions = new LinkedHashSet<>();

    /**
     * 是否 AM 超管：接入平台据此放行管理类接口，避免再自行推断角色。
     */
    private boolean superAdmin;
}
