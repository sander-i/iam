// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.util;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

import java.net.URI;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * 平台导航入口解析。
 * <p>
 * 导航入口来自 {@code iam.iam_platform_client.redirect_uris}，但同一个平台可能登记了
 * 多个入口（域名 + IP + 内网域名）。直接取第一条会在多入口部署时把用户带到旧域名，
 * 因此先按当前请求 Host 选回调，再推导登录入口。
 * </p>
 */
@Slf4j
public final class NavEntryResolver {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private NavEntryResolver() {
    }

    /** JSON 数组 → 列表；非法输入返回空列表 */
    public static List<String> parseRedirectUris(String json) {
        if (json == null || json.trim().isEmpty()) {
            return Collections.emptyList();
        }
        try {
            List<String> uris = MAPPER.readValue(json, new TypeReference<List<String>>() {
            });
            return uris == null ? Collections.emptyList() : uris;
        } catch (Exception e) {
            // 解析失败不能静默：DB 里的 JSON 损坏会让平台从导航里无声消失
            log.warn("解析平台回调白名单失败：{}", e.getMessage());
            return Collections.emptyList();
        }
    }

    /**
     * 选回调地址：host 完全相同优先 → 同后缀次之 → 回退第一条。
     * 列表为空返回 null。
     */
    public static String selectRedirectUri(List<String> uris, String requestHost,
                                           List<String> allowedDomainSuffixes) {
        if (uris == null || uris.isEmpty()) {
            return null;
        }
        String target = normalizeHost(requestHost);
        if (target != null) {
            for (String uri : uris) {
                URI parsed = toUri(uri);
                if (parsed != null && target.equalsIgnoreCase(parsed.getHost())) {
                    return uri;
                }
            }
            for (String uri : uris) {
                URI parsed = toUri(uri);
                if (parsed != null && sameDomain(parsed.getHost(), target, allowedDomainSuffixes)) {
                    return uri;
                }
            }
        }
        return uris.get(0);
    }

    /**
     * 由回调地址推导平台登录入口：
     * {@code http://host/xxx/sso/callback} → {@code http://host/xxx/sso/login?redirect=/}。
     * 路径匹配大小写不敏感；非 http(s) 或找不到 {@code /sso/callback} 返回 null。
     */
    public static String deriveLoginEntry(String redirectUri) {
        if (redirectUri == null) {
            return null;
        }
        String lower = redirectUri.toLowerCase(Locale.ROOT);
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            return null;
        }
        int index = lower.indexOf("/sso/callback");
        if (index <= 0) {
            return null;
        }
        return redirectUri.substring(0, index) + "/sso/login?redirect=/";
    }

    /**
     * 同域判定：host 相同，或双方都以某个允许后缀结尾（后缀按 {@code .suffix} 比较）。
     */
    public static boolean sameDomain(String host, String requestHost,
                                     List<String> allowedDomainSuffixes) {
        String a = normalizeHost(host);
        String b = normalizeHost(requestHost);
        if (a == null || b == null) {
            return false;
        }
        if (a.equalsIgnoreCase(b)) {
            return true;
        }
        if (allowedDomainSuffixes == null || allowedDomainSuffixes.isEmpty()) {
            return false;
        }
        for (String suffix : allowedDomainSuffixes) {
            if (suffix == null || suffix.trim().isEmpty()) {
                continue;
            }
            String normalized = suffix.trim().toLowerCase(Locale.ROOT);
            if (!normalized.startsWith(".")) {
                normalized = "." + normalized;
            }
            if (endsWithDomain(a, normalized) && endsWithDomain(b, normalized)) {
                return true;
            }
        }
        return false;
    }

    private static boolean endsWithDomain(String host, String dotSuffix) {
        return host.endsWith(dotSuffix) || host.equals(dotSuffix.substring(1));
    }

    private static URI toUri(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        try {
            URI uri = URI.create(raw.trim());
            return uri.getHost() == null ? null : uri;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** 去掉端口与空白，转小写；IPv6 方括号外的冒号不当作端口分隔 */
    public static String normalizeHost(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return null;
        }
        // 代理链可能给出 "a.example, b.example"，只取最左（原始客户端视角的那个）
        int comma = value.indexOf(',');
        if (comma > 0) {
            value = value.substring(0, comma).trim();
        }
        if (value.isEmpty()) {
            return null;
        }
        if (value.startsWith("[")) {
            int end = value.indexOf(']');
            if (end > 0) {
                value = value.substring(0, end + 1);
            }
        } else if (countColons(value) > 1) {
            // 无方括号的 IPv6（如 "::1"）：整段就是主机，不能按端口截断
            return value.toLowerCase(Locale.ROOT);
        } else {
            int colon = value.lastIndexOf(':');
            if (colon > 0) {
                value = value.substring(0, colon);
            }
        }
        return value.toLowerCase(Locale.ROOT);
    }

    private static int countColons(String value) {
        int count = 0;
        for (int i = 0; i < value.length(); i++) {
            if (value.charAt(i) == ':') {
                count++;
            }
        }
        return count;
    }
}
