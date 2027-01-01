// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * SSO 契约用户档案（§6.3：含 userId、roles、token）。
 * 已去旧实体耦合（UserVO/AccountVO/RoleVO/PermissionVO），改为基础字段。
 */
@Data
public class UserProfileDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 全局用户 ID（iam_user.id） */
    private Long userId;

    /** 账号名（该平台内登录名） */
    private String account;

    /** 姓名 */
    private String realName;

    /** 角色编码集合 */
    private List<String> roles;

    /** 登录成功后签发的 SSO 令牌（JWT） */
    private String token;
}
