// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * SSO 接入指南（代理 sso /internal/clients/{clientId}/guide 返回，字段对齐 SsoClientGuide）。
 */
@Data
public class SsoClientGuideDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String clientId;

    private String name;

    private String clientType;

    private String pomXml;

    private String installNote;

    private String ymlConf;

    private String backendGuide;

    private String frontendGuide;

    private String nginxConf;

    private String sdkVersion;

    private String packagePath;
}
