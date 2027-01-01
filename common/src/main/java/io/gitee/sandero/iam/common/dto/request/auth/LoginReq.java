// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.dto.request.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class LoginReq {

    @NotBlank(message = "平台编码不能为空")
    private String platformCode;

    @NotBlank(message = "账号不能为空")
    @Size(min = 4, max = 20, message = "当前账号不符合规范")
    private String account;

    /** 登录仅校验非空与长度上限：密码策略只应在注册/改密时约束，否则旧密码或含特殊字符的密码会被提前拒绝；
     *  上限防止超长密码（BCrypt 仅使用前 72 字节）。 */
    @NotBlank(message = "密码不能为空")
    @Size(max = 128, message = "密码长度超出限制")
    private String password;

}
