// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.dto.request.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 重置密码请求：弱校验（手机号 / 邮箱任一匹配即可），至少填一个。
 */
@Data
public class ResetPasswordReq {

    @NotBlank(message = "平台编码不能为空")
    private String platformCode;

    @NotBlank(message = "用户名不能为空")
    private String username;

    /** 手机号（与 email 二选一） */
    private String mobile;

    /** 邮箱（与 mobile 二选一） */
    private String email;

    @NotBlank(message = "新密码不能为空")
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d)[A-Za-z\\d]{8,20}$",
            message = "密码需包含字母数字且长度8-20")
    private String newPassword;
}
