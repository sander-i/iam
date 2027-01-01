// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 用户简要信息（供内部接口/接入平台展示创建人、选择授权用户等场景使用）。
 */
@Data
public class IamUserBriefVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    /** 全局用户编号/工号，可作为登录账号名展示 */
    private String userNo;

    /** 姓名 */
    private String realName;

    /** 1=启用 0=禁用 */
    private Integer status;
}
