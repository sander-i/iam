// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;

import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 敏感字段脱敏（§11）：操作日志 params 落库前将 password/token/secret/captcha 等替换为 ***。
 */
@Slf4j
public final class SensitiveDataMasker {

    private static final String MASK = "***";

    private static final Set<String> SENSITIVE_KEYS = Set.of(
            "password", "oldPassword", "newPassword", "confirmPassword",
            "token", "accessToken", "refreshToken", "idToken", "internalToken",
            "secret", "clientSecret", "appSecret", "captcha", "code", "credential");

    private static final Pattern KV_PATTERN = Pattern.compile(
            "(?i)(\"?(?:password|token|secret|captcha|credential)\"?\s*[:=]\s*\"?)[^,&\"}\\s]+");

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private SensitiveDataMasker() {
    }

    /** 脱敏：优先按 JSON 结构递归处理，非 JSON 回退正则。 */
    public static String mask(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        try {
            JsonNode node = MAPPER.readTree(text);
            maskNode(node);
            return MAPPER.writeValueAsString(node);
        } catch (Exception e) {
            return KV_PATTERN.matcher(text).replaceAll("$1" + MASK);
        }
    }

    /** 脱敏 Map（返回原 Map，值就地替换）。 */
    public static Map<String, Object> maskMap(Map<String, Object> map) {
        if (map == null) {
            return null;
        }
        map.replaceAll((k, v) -> isSensitiveKey(k) ? MASK : v);
        return map;
    }

    public static boolean isSensitiveKey(String key) {
        if (key == null) {
            return false;
        }
        String lower = key.toLowerCase();
        for (String s : SENSITIVE_KEYS) {
            if (lower.equals(s) || lower.endsWith(s) || lower.contains(s)) {
                return true;
            }
        }
        return false;
    }

    private static void maskNode(JsonNode node) {
        if (node == null) {
            return;
        }
        if (node.isObject()) {
            ObjectNode obj = (ObjectNode) node;
            Iterator<String> names = obj.fieldNames();
            while (names.hasNext()) {
                String name = names.next();
                if (isSensitiveKey(name)) {
                    obj.put(name, MASK);
                } else {
                    maskNode(obj.get(name));
                }
            }
        } else if (node.isArray()) {
            ArrayNode arr = (ArrayNode) node;
            for (JsonNode child : arr) {
                maskNode(child);
            }
        }
    }
}
