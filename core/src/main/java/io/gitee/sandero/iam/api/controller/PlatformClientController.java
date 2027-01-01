// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import io.gitee.sandero.iam.common.dto.SsoClientGuideDTO;
import io.gitee.sandero.iam.common.entity.IamPlatformClient;
import io.gitee.sandero.iam.infrastructure.context.PlatformContextHolder;
import io.gitee.sandero.iam.domain.service.IamPlatformClientService;
import io.gitee.sandero.iam.infrastructure.permission.RequiresPermission;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.gitee.sandero.iam.common.vo.PageResult;
import org.springframework.web.bind.annotation.RequestParam;
import org.tools.bedrock.exception.BusinessException;
import org.tools.bedrock.http.resp.R;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 平台接入客户端接口（§7.4）。
 */
@RestController
@RequestMapping("/api/v1/platform/clients")
@RequiredArgsConstructor
public class PlatformClientController {

    /** 平台接入客户端写操作仅允许在 IAM 控制台平台（platform_id=1）上下文中执行。 */
    private static final long CONSOLE_PLATFORM_ID = 1L;

    private final IamPlatformClientService iamPlatformClientService;
    private final ObjectMapper objectMapper;
    private final SsoGuideProxyService ssoGuideProxyService;

    @GetMapping
    @RequiresPermission("plat:client:list")
    public R<PageResult<IamPlatformClient>> list(@RequestParam(defaultValue = "1") long page,
                                                 @RequestParam(defaultValue = "20") long size) {
        Long platformId = PlatformContextHolder.platformId();
        Page<IamPlatformClient> p = iamPlatformClientService.lambdaQuery()
                .eq(platformId != null, IamPlatformClient::getPlatformId, platformId)
                .isNull(IamPlatformClient::getDeleteTime)
                .page(new Page<>(page, size));
        p.getRecords().forEach(this::maskSecret);
        return R.ok(new PageResult<>(p.getRecords(), p.getTotal(), page, size));
    }

    @PostMapping
    @RequiresPermission("plat:client:create")
    public R<LinkedHashMap<String, Object>> create(@RequestBody IamPlatformClient client) {
        requireConsolePlatform();
        Long platformId = PlatformContextHolder.platformId();
        client.setPlatformId(platformId);
        IamPlatformClientService.CreatedClient created = iamPlatformClientService.createClient(client);
        maskSecret(created.client());
        LinkedHashMap<String, Object> body = new LinkedHashMap<>();
        body.put("client", created.client());
        body.put("clientSecret", created.plainSecret()); // 明文仅此一次
        return R.ok(body);
    }

    @PutMapping("/{clientId}")
    @RequiresPermission("plat:client:update")
    public R<Boolean> update(@PathVariable String clientId, @RequestBody IamPlatformClient client) {
        requireConsolePlatform();
        IamPlatformClient exist = iamPlatformClientService.getByClientId(clientId);
        if (exist == null) {
            return R.fail("客户端不存在");
        }
        // getByClientId 绕过租户拦截器（client_id 全局唯一），可能查到其他平台的客户端。
        // 列表在"全部平台"视图下也会显示所有平台的数据，但写入只允许当前平台。
        // 跨平台写入会被租户拦截器改写成 platform_id 条件、影响 0 行；旧代码忽略
        // updateById 返回值，前端看到"保存成功"而数据未变。这里显式拒绝。
        Long platformId = PlatformContextHolder.platformId();
        if (platformId == null || !platformId.equals(exist.getPlatformId())) {
            return R.fail("该客户端属于平台 " + exist.getPlatformId() + "，请先切换到该平台再编辑");
        }
        // 显式 set 每个可编辑字段：updateById 默认忽略 null，会导致"清空字段"不生效。
        // 注意 DDL 约束：name / client_type / redirect_uris / status 为 NOT NULL，
        // 且 redirect_uris 是 JSON 列，不能写空串，清空时写合法 JSON 数组 []。
        String name = client.getName();
        if (name == null || name.isBlank()) {
            return R.fail("客户端名称不能为空");
        }
        String clientType = client.getClientType();
        if (clientType == null || clientType.isBlank()) {
            return R.fail("客户端类型不能为空");
        }
        String redirectUris = client.getRedirectUris();
        if (redirectUris == null || redirectUris.isBlank()) {
            redirectUris = "[]";
        }
        Integer status = client.getStatus() == null ? 1 : client.getStatus();
        // loginCustomization 不在此更新，定制化统一走 /customization 专用接口，
        // 避免列表里的旧值把已保存的定制化配置覆盖回去。
        boolean updated = iamPlatformClientService.lambdaUpdate()
                .eq(IamPlatformClient::getId, exist.getId())
                .set(IamPlatformClient::getName, name)
                .set(IamPlatformClient::getClientType, clientType)
                .set(IamPlatformClient::getRedirectUris, redirectUris)
                .set(IamPlatformClient::getPostLogoutRedirectUris, blankToNull(client.getPostLogoutRedirectUris()))
                .set(IamPlatformClient::getLogoutCallbackUrl, blankToNull(client.getLogoutCallbackUrl()))
                .set(IamPlatformClient::getScope, blankToNull(client.getScope()))
                .set(IamPlatformClient::getStatus, status)
                .set(IamPlatformClient::getRemark, blankToNull(client.getRemark()))
                .set(IamPlatformClient::getUpdateTime, LocalDateTime.now())
                .update();
        return updated ? R.ok(true) : R.fail("保存失败：客户端可能已被删除");
    }

    /** JSON / 可空字符列：空串归一为 null，避免写进 JSON 列时报错。 */
    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    @DeleteMapping("/{clientId}")
    @RequiresPermission("plat:client:delete")
    public R<Boolean> delete(@PathVariable String clientId) {
        requireConsolePlatform();
        IamPlatformClient exist = iamPlatformClientService.getByClientId(clientId);
        if (exist == null) {
            return R.fail("客户端不存在");
        }
        iamPlatformClientService.removeById(exist.getId());
        return R.ok(true);
    }

    @PostMapping("/{clientId}/secret")
    @RequiresPermission("plat:client:secret")
    public R<String> resetSecret(@PathVariable String clientId) {
        requireConsolePlatform();
        IamPlatformClient exist = iamPlatformClientService.getByClientId(clientId);
        if (exist == null) {
            return R.fail("客户端不存在");
        }
        return R.ok(iamPlatformClientService.resetSecret(exist.getId()));
    }

    /** 接入指南：优先代理 SSO 富指南（pom/yml/前后端/nginx），SSO 不可达时降级本地简版。 */
    @GetMapping("/{clientId}/guide")
    @RequiresPermission("plat:client:guide")
    public R<Serializable> guide(@PathVariable String clientId) {
        IamPlatformClient exist = iamPlatformClientService.getByClientId(clientId);
        if (exist == null) {
            return R.fail("客户端不存在");
        }
        SsoClientGuideDTO rich = ssoGuideProxyService.fetchGuide(clientId);
        if (rich != null) {
            return R.ok(rich);
        }
        LinkedHashMap<String, Object> guide = new LinkedHashMap<>();
        guide.put("clientId", exist.getClientId());
        guide.put("clientType", exist.getClientType());
        guide.put("redirectUris", exist.getRedirectUris());
        guide.put("postLogoutRedirectUris", exist.getPostLogoutRedirectUris());
        guide.put("scope", exist.getScope());
        guide.put("endpoints", endpoints());
        guide.put("steps", List.of(
                "1) 保存 client_id / client_secret（secret 仅创建或重置时展示一次）",
                "2) 授权码模式跳转：/oauth/authorize?response_type=code&client_id=" + exist.getClientId() + "&redirect_uri=<回调>&scope=<范围>&state=<随机值>",
                "3) 回调后用 code 调 /oauth/token 换取 access_token / id_token",
                "4) 携带 access_token 调 /oauth/userinfo 获取用户信息",
                "5) 登出调 /oauth/logout 并携带 post_logout_redirect_uri",
                "6) 可通过 /.well-known/openid-configuration 自动发现端点"
        ));
        return R.ok(guide);
    }
    /** 下载接入包：优先代理 SSO zip 包；SSO 不可达时降级本地配置 JSON。 */
    @GetMapping("/{clientId}/package")
    @RequiresPermission("plat:client:download")
    public ResponseEntity<byte[]> downloadPackage(@PathVariable String clientId,
                                                  @RequestParam(required = false) String items) {
        SsoGuideProxyService.PackageDownload pkg = ssoGuideProxyService.fetchPackage(clientId, items);
        if (pkg != null) {
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + pkg.fileName() + "\"")
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .body(pkg.content());
        }
        IamPlatformClient exist = iamPlatformClientService.getByClientId(clientId);
        if (exist == null) {
            return ResponseEntity.status(404)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("{\"message\":\"客户端不存在\"}".getBytes(StandardCharsets.UTF_8));
        }
        Map<String, Object> pkgJson = new LinkedHashMap<>();
        pkgJson.put("clientId", exist.getClientId());
        pkgJson.put("name", exist.getName());
        pkgJson.put("clientType", exist.getClientType());
        pkgJson.put("redirectUris", exist.getRedirectUris());
        pkgJson.put("postLogoutRedirectUris", exist.getPostLogoutRedirectUris());
        pkgJson.put("logoutCallbackUrl", exist.getLogoutCallbackUrl());
        pkgJson.put("scope", exist.getScope());
        pkgJson.put("loginCustomization", exist.getLoginCustomization());
        pkgJson.put("endpoints", endpoints());
        byte[] bytes;
        try {
            bytes = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(pkgJson);
        } catch (JsonProcessingException e) {
            return ResponseEntity.internalServerError().build();
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"client-" + exist.getClientId() + ".json\"")
                .contentType(MediaType.APPLICATION_JSON)
                .body(bytes);
    }
    private Map<String, String> endpoints() {
        Map<String, String> e = new LinkedHashMap<>();
        e.put("discovery", "/.well-known/openid-configuration");
        e.put("authorize", "/oauth/authorize");
        e.put("token", "/oauth/token");
        e.put("userinfo", "/oauth/userinfo");
        e.put("logout", "/oauth/logout");
        return e;
    }

    /** client_secret 不可回显（仅创建/重置时返回一次明文） */
    private void maskSecret(IamPlatformClient client) {
        if (client != null) {
            client.setClientSecret(null);
        }
    }

    /**
     * 读取定制化：返回**归一化后的 v2**（v1 存量在读取时自动升级），供管理端表单编辑。
     * <p>表单永远只面对 v2，避免“打开 v1 老配置 → 保存 → 老字段被清空”。</p>
     * <p>SSO 不可达或库中结构非法时明确报错，而不是把原始 JSON 抛给表单。</p>
     */
    @GetMapping("/{clientId}/customization")
    @RequiresPermission("plat:client:customize")
    public R<Serializable> getCustomization(@PathVariable String clientId) {
        IamPlatformClient exist = iamPlatformClientService.getByClientId(clientId);
        if (exist == null) {
            return R.fail("客户端不存在");
        }
        String raw = exist.getLoginCustomization();
        // 存量脏数据兼容：旧代码曾把 NullNode 序列化成字符串 "null" 写入该列，
        // 读取时按"无配置"处理，避免前端把它当成有效配置载入后覆盖。
        if (raw == null || raw.trim().isEmpty() || "null".equals(raw.trim())) {
            return R.ok(null);
        }
        SsoGuideProxyService.ValidationResult result = ssoGuideProxyService.validateCustomization(raw);
        if (result == null) {
            return R.fail("SSO 服务不可达，无法读取定制化配置");
        }
        if (!result.valid()) {
            return R.fail("库中定制化配置结构非法：" + result.structuralError());
        }
        if (result.remoteEmpty() || result.customization() == null) {
            return R.ok(null);
        }
        try {
            return R.ok(objectMapper.writeValueAsString(result.customization()));
        } catch (JsonProcessingException e) {
            return R.fail("定制化配置序列化失败");
        }
    }

    /**
     * 校验定制化（不落库，供表单保存前检查与预览）。
     * <p>代理 SSO {@code POST /oauth/customization/validate}；SSO 不可达时明确报错，不静默放行。</p>
     */
    @PostMapping("/{clientId}/customization/validate")
    @RequiresPermission("plat:client:customize")
    public R<Serializable> validateCustomization(@PathVariable String clientId,
                                           @RequestBody(required = false) String customization) {
        IamPlatformClient exist = iamPlatformClientService.getByClientId(clientId);
        if (exist == null) {
            return R.fail("客户端不存在");
        }
        SsoGuideProxyService.ValidationResult result =
                ssoGuideProxyService.validateCustomization(normalizePayload(customization));
        if (result == null) {
            return R.fail("SSO 服务不可达，无法校验定制化配置");
        }
        if (!result.valid()) {
            return R.fail(result.structuralError());
        }
        if (result.remoteEmpty()) {
            return R.fail("SSO 返回的定制化数据为空");
        }
        LinkedHashMap<String, Object> body = new LinkedHashMap<>();
        body.put("valid", true);
        body.put("warnings", result.warnings());
        body.put("customization", result.customization());
        return R.ok(body);
    }

    /**
     * 保存定制化：先经 SSO 校验，落库的是**归一化后的配置**，不是原始输入。
     * <p>结构非法或 SSO 不可达一律拒绝，避免脏配置进库。</p>
     */
    @PutMapping("/{clientId}/customization")
    @RequiresPermission("plat:client:customize")
    public R<Serializable> updateCustomization(@PathVariable String clientId,
                                         @RequestBody(required = false) String customization) {
        requireConsolePlatform();
        IamPlatformClient exist = iamPlatformClientService.getByClientId(clientId);
        if (exist == null) {
            return R.fail("客户端不存在");
        }
        String normalized = null;
        String payload = normalizePayload(customization);
        if (payload != null) {
            SsoGuideProxyService.ValidationResult result = ssoGuideProxyService.validateCustomization(payload);
            if (result == null) {
                return R.fail("SSO 服务不可达，定制化未保存");
            }
            if (!result.valid()) {
                return R.fail("定制化配置非法：" + result.structuralError());
            }
            if (result.remoteEmpty()) {
                return R.fail("SSO 返回的定制化数据为空，定制化未保存");
            }
            // NullNode 不是 Java null：valueToTree(null) 会返回 NullNode，
            // 旧守卫只判 != null 会把字符串 "null" 写进库。这里显式排除。
            if (result.customization() != null && !result.customization().isNull()) {
                try {
                    normalized = objectMapper.writeValueAsString(result.customization());
                } catch (JsonProcessingException e) {
                    return R.fail("定制化配置序列化失败");
                }
            }
        }
        iamPlatformClientService.lambdaUpdate()
                .eq(IamPlatformClient::getId, exist.getId())
                .set(IamPlatformClient::getLoginCustomization, normalized)
                .update();
        LinkedHashMap<String, Object> body = new LinkedHashMap<>();
        body.put("saved", true);
        return R.ok(body);
    }
    /** 非 IAM 控制台平台上下文时拒绝写操作。 */
    private void requireConsolePlatform() {
        Long pid = PlatformContextHolder.platformId();
        if (pid == null || pid != CONSOLE_PLATFORM_ID) {
            throw new BusinessException("平台数据仅允许在 IAM 控制台平台下操作");
        }
    }

    /**
     * 定制化请求体归一。
     * <p>axios 在 Content-Type: application/json 下会把空字符串序列化成两个字面量引号
     * {@code ""}，因此「无 body」与 {@code ""} 都按空配置处理，避免前端清空配置时
     * 被 SSO 判成「定制化配置必须是 JSON 对象」。</p>
     */
    private static String normalizePayload(String body) {
        if (body == null) {
            return null;
        }
        String trimmed = body.trim();
        if (trimmed.isEmpty() || "\"\"".equals(trimmed)) {
            return null;
        }
        return body;
    }
}
