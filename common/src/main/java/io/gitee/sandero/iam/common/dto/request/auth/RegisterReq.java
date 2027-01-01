// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.dto.request.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterReq {

    @NotBlank(message = "平台编码不能为空")
    private String platformCode;

    @NotBlank(message = "用户名不能为空")
    @Size(min = 4, max = 20, message = "用户名长度规范4-20")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d)[A-Za-z\\d]{8,20}$",
            message = "密码需包含字母数字且长度8-20")
    private String password;

    /** 手机号（与 email 二选一，至少填一个）。格式校验在上游 Controller / Service 层。 */
    @Size(max = 20, message = "手机号过长")
    private String mobile;

    /** 邮箱（与 mobile 二选一，至少填一个）。格式校验在上游 Controller / Service 层。 */
    @Size(max = 128, message = "邮箱过长")
    private String email;

}
