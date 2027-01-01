// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.controller;

import lombok.extern.slf4j.Slf4j;
import io.gitee.sandero.iam.common.dto.SsoClientGuideDTO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;
import org.tools.bedrock.http.resp.R;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * SSO 接入指南/接入包代理（§7.4）。
 * 调 SSO 内部接口 internal/clients/*（X-Internal-Token），SSO 不可达时降级由调用方处理。
 */
@Slf4j
@Service
public class SsoGuideProxyService {

    private final RestTemplate restTemplate;
    private final String baseUrl;
    private final String internalToken;
    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper =
            new com.fasterxml.jackson.databind.ObjectMapper();

    public SsoGuideProxyService(@Value("${sso.url:http://localhost:8443}") String ssoUrl,
                                @Value("${iam.platform-auth.internal-token:change-me-internal-token}") String internalToken) {
        this.restTemplate = new RestTemplate();
        this.baseUrl = StringUtils.trimTrailingCharacter(ssoUrl, '/');
        this.internalToken = internalToken;
    }

    /** 拉取富指南；SSO 失败/拒绝时返回 null（调用方降级为本地简版）。 */
    public SsoClientGuideDTO fetchGuide(String clientId) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set("X-Internal-Token", internalToken);
            headers.setAccept(List.of(MediaType.APPLICATION_JSON));
            ResponseEntity<R<SsoClientGuideDTO>> resp = restTemplate.exchange(
                    baseUrl + "/internal/clients/" + clientId + "/guide?withSecret=true",
                    HttpMethod.GET, new HttpEntity<>(headers),
                    new ParameterizedTypeReference<>() { });
            R<SsoClientGuideDTO> body = resp.getBody();
            if (body == null || !body.isSuccess() || body.getData() == null) {
                log.warn("SSO guide 接口返回异常: clientId={}", clientId);
                return null;
            }
            return body.getData();
        } catch (Exception e) {
            log.warn("SSO guide 代理失败，降级本地指南: clientId={}, err={}", clientId, e.getMessage());
            return null;
        }
    }

    /** 代理下载接入包 zip；SSO 失败时返回 null。文件名取自 Content-Disposition。 */
    public PackageDownload fetchPackage(String clientId, String items) {
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set("X-Internal-Token", internalToken);
            String uri = baseUrl + "/internal/clients/" + clientId + "/package"
                    + (StringUtils.hasText(items) ? "?items=" + items : "");
            ResponseEntity<byte[]> resp = restTemplate.exchange(uri, HttpMethod.GET,
                    new HttpEntity<>(headers), byte[].class);
            if (!resp.getStatusCode().is2xxSuccessful()) {
                return null;
            }
            byte[] bytes = resp.getBody();
            if (bytes == null || bytes.length == 0) {
                return null;
            }
            String fileName = null;
            String cd = resp.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION);
            if (cd != null && cd.contains("filename=\"")) {
                fileName = cd.substring(cd.indexOf("filename=\"") + 10).replaceAll("\".*$", "");
            }
            String name = (fileName == null || fileName.isBlank())
                    ? "sso-client-" + clientId + ".zip" : fileName;
            return new PackageDownload(name, bytes);
        } catch (Exception e) {
            log.warn("SSO package 代理失败: clientId={}, err={}", clientId, e.getMessage());
            return null;
        }
    }

    public record PackageDownload(String fileName, byte[] content) { }

    /**
     * 校验结果（对齐 sso-server {@code POST /oauth/customization/validate}）。
     *
     * @param structuralError 结构非法原因；非 null 表示应拒绝保存
     * @param warnings        被丢弃/修正的条目
     * @param customization   归一化后的配置（落库应使用它，而非原始输入）
     * @param remoteEmpty     SSO 可达但响应 data 为空，与"SSO 不可达"区分开
     */
    public record ValidationResult(String structuralError,
                                   List<String> warnings,
                                   com.fasterxml.jackson.databind.JsonNode customization,
                                   boolean remoteEmpty) {

        public ValidationResult(String structuralError, List<String> warnings,
                                com.fasterxml.jackson.databind.JsonNode customization) {
            this(structuralError, warnings, customization, false);
        }

        public boolean valid() {
            return structuralError == null;
        }
    }

    /**
     * 调用 SSO 校验定制化 JSON。
     * <p>SSO 不可达时返回 {@code null}，调用方需自行决定降级策略（当前为拒绝保存）。</p>
     *
     * @param json 待校验的定制化 JSON（可为 null）
     */
    public ValidationResult validateCustomization(String json) {
        if (json == null || json.trim().isEmpty()) {
            return new ValidationResult(null, List.of(), null);
        }
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set("X-Internal-Token", internalToken);
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setAccept(List.of(MediaType.APPLICATION_JSON));
            ResponseEntity<R<LinkedHashMap<String, Object>>> resp = restTemplate.exchange(
                    baseUrl + "/oauth/customization/validate",
                    HttpMethod.POST, new HttpEntity<>(json, headers),
                    new ParameterizedTypeReference<>() { });
            R<LinkedHashMap<String, Object>> body = resp.getBody();
            if (body == null) {
                log.warn("SSO validate 返回空响应体");
                return null;
            }
            if (!body.isSuccess()) {
                // 结构非法：SSO 返回 400 + R.fail(原因)
                return new ValidationResult(body.getMessage(), List.of(), null);
            }
            LinkedHashMap<String, Object> data = body.getData();
            if (data == null) {
                // SSO 可达但返回空 data：不能当成"不可达"，否则前端会把真实错误
                // 误判为网络故障。用 remoteEmpty 标记交给调用方决定文案。
                return new ValidationResult(null, List.of(), null, true);
            }
            List<String> warnings = new ArrayList<>();
            Object rawWarnings = data.get("warnings");
            if (rawWarnings instanceof List<?> list) {
                for (Object item : list) {
                    warnings.add(String.valueOf(item));
                }
            }
            com.fasterxml.jackson.databind.JsonNode customization = objectMapper.valueToTree(data.get("customization"));
            return new ValidationResult(null, warnings, customization);
        } catch (org.springframework.web.client.HttpClientErrorException.BadRequest e) {
            String reason = e.getResponseBodyAsString();
            try {
                R<?> parsed = objectMapper.readValue(reason, R.class);
                if (parsed.getMessage() != null) {
                    reason = parsed.getMessage();
                }
            } catch (Exception ignored) {
                // 保持原始响应体
            }
            return new ValidationResult(reason, List.of(), null);
        } catch (Exception e) {
            log.warn("SSO validate 代理失败: err={}", e.getMessage());
            return null;
        }
    }
}
