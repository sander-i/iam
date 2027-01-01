// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.common.service;

import io.gitee.sandero.iam.common.dto.PlatformAuthDTO;
import io.gitee.sandero.iam.common.entity.IamPlatformClient;

import java.util.ArrayList;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.tools.bedrock.http.resp.R;

/**
 * 平台授权接口（供 SSO 服务端调用，X-Internal-Token 保护）。
 * 唯一契约：SSO 侧不再保留本地副本（见 docs/iam-refactor.md §8.2）。
 */
@FeignClient(value = "iam", path = "/iam/api/v1/platform-auth", contextId = "v1/platform-auth", url = "${iam.url:}")
public interface PlatformAuthClient {

    @GetMapping("/client/{clientId}/platform")
    R<PlatformAuthDTO> getPlatformByClientId(@PathVariable("clientId") String clientId,
                                             @RequestHeader("X-Internal-Token") String internalToken);

    @GetMapping("/clients")
    R<ArrayList<IamPlatformClient>> listClients(@RequestHeader("X-Internal-Token") String internalToken);

    @GetMapping("/client/{clientId}")
    R<IamPlatformClient> getClientConfig(@PathVariable("clientId") String clientId,
                                         @RequestHeader("X-Internal-Token") String internalToken);

    @GetMapping("/code/{platformCode}/platform")
    R<PlatformAuthDTO> getPlatformByCode(@PathVariable("platformCode") String platformCode,
                                         @RequestHeader("X-Internal-Token") String internalToken);

    @GetMapping("/user/{userId}/platform/{platformId}/authorized")
    R<Boolean> isAuthorized(@PathVariable("userId") Long userId, @PathVariable("platformId") Long platformId,
                            @RequestHeader("X-Internal-Token") String internalToken);

    @PostMapping("/user/{userId}/platform/{platformId}/authorize")
    R<Boolean> authorize(@PathVariable("userId") Long userId, @PathVariable("platformId") Long platformId,
                         @RequestHeader("X-Internal-Token") String internalToken);

    @PostMapping("/user/{userId}/platform/{platformId}/revoke")
    R<Boolean> revoke(@PathVariable("userId") Long userId, @PathVariable("platformId") Long platformId,
                      @RequestHeader("X-Internal-Token") String internalToken);
}
