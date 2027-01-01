// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.gitee.sandero.iam.common.entity.IamPlatformClient;

import java.util.List;

/**
 * 平台接入客户端域服务（iam_platform_client，原 SSO sso_client）。
 */
public interface IamPlatformClientService extends IService<IamPlatformClient> {

    /**
     * 平台下客户端列表。
     */
    List<IamPlatformClient> listByPlatform(Long platformId);

    /** 全量客户端（跨平台，供 SSO CORS 白名单等内部查询）。 */
    List<IamPlatformClient> listAll();

    /**
     * 按 client_id 查询（含 secret，供 SSO 内部拉取）。
     */
    IamPlatformClient getByClientId(String clientId);

    /**
     * 创建：生成 client_id 与 client_secret（SHA-256 哈希存储），明文 secret 仅本次返回。
     */
    CreatedClient createClient(IamPlatformClient client);

    /**
     * 重置密钥：生成新 secret，返回明文（仅此一次）。
     */
    String resetSecret(Long id);

    /** 创建结果（携带一次性明文 secret）。 */
    record CreatedClient(IamPlatformClient client, String plainSecret) {
    }
}
