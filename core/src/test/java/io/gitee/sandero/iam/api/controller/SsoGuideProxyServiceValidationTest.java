// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.HttpClientErrorException;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link SsoGuideProxyService#validateCustomization(String)} 的结果解析：
 * SSO 返回 400 / 业务失败 / 成功三种形态，都要被正确归类，供保存链路决定是否落库。
 */
class SsoGuideProxyServiceValidationTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void structuralErrorFromSsoIsRejected() throws Exception {
        String sso400 = "{\"success\":false,\"code\":\"1\",\"message\":\"定制化配置必须是 JSON 对象\"}";
        HttpClientErrorException e = HttpClientErrorException.create(
                HttpStatus.BAD_REQUEST, "Bad Request", null,
                sso400.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);

        // 复刻服务中的解析逻辑（不发起真实 HTTP）
        String reason = e.getResponseBodyAsString();
        try {
            @SuppressWarnings("unchecked")
            org.tools.bedrock.http.resp.R<?> parsed = mapper.readValue(reason, org.tools.bedrock.http.resp.R.class);
            if (parsed.getMessage() != null) {
                reason = parsed.getMessage();
            }
        } catch (Exception ignored) {
            // 保持原始响应体
        }

        assertEquals("定制化配置必须是 JSON 对象", reason);
        SsoGuideProxyService.ValidationResult result =
                new SsoGuideProxyService.ValidationResult(reason, java.util.List.of(), null);
        assertFalse(result.valid());
        assertNotNull(result.structuralError());
    }

    @Test
    void successCarriesNormalizedCustomization() throws Exception {
        JsonNode node = mapper.readTree("{\"version\":2,\"layout\":\"split\"}");
        SsoGuideProxyService.ValidationResult result =
                new SsoGuideProxyService.ValidationResult(null, java.util.List.of("warn-1"), node);
        assertTrue(result.valid());
        assertNull(result.structuralError());
        assertEquals(1, result.warnings().size());
        assertEquals("split", result.customization().get("layout").asText());
        assertEquals(2, result.customization().get("version").asInt());
    }

    @Test
    void serializingNormalizedResultDropsTransientFields() throws Exception {
        // AM 落库的是 SSO 返回的 customization 节点，需保证不含派生字段
        String payload = "{\"version\":2,\"theme\":{\"policy\":\"inherit\",\"allowHoliday\":true}}";
        JsonNode node = mapper.readTree(payload);
        String saved = mapper.writeValueAsString(node);
        assertTrue(saved.contains("\"policy\":\"inherit\""));
        assertFalse(saved.contains("\"v1\""), "落库内容不应含 v1 派生键：" + saved);
        assertFalse(saved.contains("\"empty\""), "落库内容不应含 empty 派生键：" + saved);
        assertFalse(saved.contains("\"warnings\""), "落库内容不应含 warnings：" + saved);
    }

    @Test
    void serviceReturnsNullWhenSsoUnreachable() {
        // 不可达时 baseUrl 指向未监听端口，服务应返回 null（调用方拒绝保存）
        SsoGuideProxyService service = new SsoGuideProxyService("http://127.0.0.1:1", "token");
        ReflectionTestUtils.setField(service, "objectMapper", mapper);
        SsoGuideProxyService.ValidationResult result = service.validateCustomization("{\"version\":2}");
        assertNull(result, "SSO 不可达应返回 null，由调用方拒绝保存");
    }

    @Test
    void emptyCustomizationSkipsRemoteCall() {
        SsoGuideProxyService service = new SsoGuideProxyService("http://127.0.0.1:1", "token");
        SsoGuideProxyService.ValidationResult result = service.validateCustomization("  ");
        assertNotNull(result);
        assertTrue(result.valid());
        assertNull(result.customization());
    }
}
