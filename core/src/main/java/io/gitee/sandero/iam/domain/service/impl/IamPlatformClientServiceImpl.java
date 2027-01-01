// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.domain.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import io.gitee.sandero.iam.common.entity.IamPlatformClient;
import io.gitee.sandero.iam.domain.service.IamPlatformClientService;
import io.gitee.sandero.iam.infrastructure.repository.IamPlatformClientMapper;
import org.springframework.stereotype.Service;
import org.tools.bedrock.exception.BusinessException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

/**
 * 平台接入客户端域服务实现。
 */
@Slf4j
@Service
public class IamPlatformClientServiceImpl extends ServiceImpl<IamPlatformClientMapper, IamPlatformClient>
        implements IamPlatformClientService {

    private static final String SECRET_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";

    @Override
    public List<IamPlatformClient> listByPlatform(Long platformId) {
        return lambdaQuery()
                // platformId == null 即「全部平台」视图（仅超管）：聚合读不过滤 platform_id（设计 §5）
                .eq(platformId != null, IamPlatformClient::getPlatformId, platformId)
                .isNull(IamPlatformClient::getDeleteTime)
                .list();
    }

    @Override
    public List<IamPlatformClient> listAll() {
        return baseMapper.selectAll();
    }

    @Override
    public IamPlatformClient getByClientId(String clientId) {
        // 跨平台查询：client_id 全局唯一，绕过租户拦截器（内部接口无平台上下文）
        return baseMapper.selectByClientId(clientId);
    }

    @Override
    public CreatedClient createClient(IamPlatformClient client) {
        String clientId = "c" + randomAlnum(20);
        String plainSecret = randomAlnum(32);
        client.setClientId(clientId);
        client.setClientSecret(sha256(plainSecret));
        client.setStatus(client.getStatus() == null ? 1 : client.getStatus());
        save(client);
        return new CreatedClient(client, plainSecret);
    }

    @Override
    public String resetSecret(Long id) {
        IamPlatformClient client = getById(id);
        if (client == null) {
            throw new BusinessException("客户端不存在");
        }
        String plainSecret = randomAlnum(32);
        lambdaUpdate()
                .eq(IamPlatformClient::getId, id)
                .set(IamPlatformClient::getClientSecret, sha256(plainSecret))
                .update();
        return plainSecret;
    }

    private String randomAlnum(int length) {
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(SECRET_CHARS.charAt(random.nextInt(SECRET_CHARS.length())));
        }
        return sb.toString();
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            throw new BusinessException("密钥哈希失败");
        }
    }
}
