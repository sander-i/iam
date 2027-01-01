// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.controller;

import com.baomidou.kisso.annotation.LoginIgnore;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import io.gitee.sandero.iam.domain.service.PlatformUserService;
import io.gitee.sandero.iam.common.dto.PlatformAuthDTO;
import io.gitee.sandero.iam.common.entity.IamPlatform;
import io.gitee.sandero.iam.common.entity.IamPlatformClient;
import io.gitee.sandero.iam.domain.service.IamPlatformClientService;
import io.gitee.sandero.iam.domain.service.IamPlatformService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.tools.bedrock.http.resp.R;

import java.util.ArrayList;

/**
 * 平台授权接口（供 SSO 服务端调用，内部令牌保护）。
 * getPlatformByClientId 依据 §7.3 改从 iam_platform_client 查平台。
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/platform-auth")
@RequiredArgsConstructor
public class PlatformAuthController {

    @Value("${iam.platform-auth.internal-token:change-me-internal-token}")
    private String internalToken;

    @Autowired
    private HttpServletRequest request;

    private final IamPlatformService iamPlatformService;
    private final IamPlatformClientService iamPlatformClientService;
    private final PlatformUserService platformUserService;

    private R<?> checkInternalToken() {
        String token = request.getHeader("X-Internal-Token");
        if (token == null || !token.equals(internalToken)) {
            log.warn("平台授权接口内部令牌校验失败");
            return R.fail("无权访问");
        }
        return null;
    }

    /**
     * 根据 SSO client_id 查询对应平台信息（§7.3：从 iam_platform_client 查）。
     */
    @LoginIgnore
    @GetMapping("/client/{clientId}/platform")
    public R<PlatformAuthDTO> getPlatformByClientId(@PathVariable("clientId") String clientId) {
        R<?> denied = checkInternalToken();
        if (denied != null) {
            return R.fail("无权访问");
        }
        IamPlatformClient pc = iamPlatformClientService.getByClientId(clientId);
        if (pc == null) {
            return R.fail("平台不存在");
        }
        if (!Integer.valueOf(1).equals(pc.getStatus())) {
            return R.fail("客户端已停用");
        }
        IamPlatform platform = iamPlatformService.getById(pc.getPlatformId());
        if (platform == null) {
            return R.fail("平台不存在");
        }
        if (!Integer.valueOf(1).equals(platform.getStatus())) {
            return R.fail("平台已停用");
        }
        return R.ok(toDTO(platform));
    }

    /**
     * 客户端全量配置（§7.4：供 SSO SsoClientRegistry 拉取，含 secret/redirect_uris/scope/customization）。
     */
    @LoginIgnore
    @GetMapping("/client/{clientId}")
    public R<IamPlatformClient> getClientConfig(@PathVariable("clientId") String clientId) {
        R<?> denied = checkInternalToken();
        if (denied != null) {
            return R.fail("无权访问");
        }
        IamPlatformClient client = iamPlatformClientService.getByClientId(clientId);
        if (client == null) {
            return R.fail("客户端不存在");
        }
        if (!Integer.valueOf(1).equals(client.getStatus())) {
            return R.fail("客户端已停用");
        }
        return R.ok(client);
    }

    /**
     * 全量客户端配置（§7.4：供 SSO CORS 白名单 / Registry.list 拉取）。
     */
    @LoginIgnore
    @GetMapping("/clients")
    public R<ArrayList<IamPlatformClient>> listClients() {
        R<?> denied = checkInternalToken();
        if (denied != null) {
            return R.fail("无权访问");
        }
        // 停用客户端不得进入 SSO Registry / CORS 白名单，否则「停用」对全量拉取无实际效果
        ArrayList<IamPlatformClient> clients = new ArrayList<>();
        for (IamPlatformClient client : iamPlatformClientService.listAll()) {
            if (Integer.valueOf(1).equals(client.getStatus())) {
                clients.add(client);
            }
        }
        return R.ok(clients);
    }

    /**
     * 根据 AM 平台编码查询平台信息。
     */
    @LoginIgnore
    @GetMapping("/code/{platformCode}/platform")
    public R<PlatformAuthDTO> getPlatformByCode(@PathVariable("platformCode") String platformCode) {
        R<?> denied = checkInternalToken();
        if (denied != null) {
            return R.fail("无权访问");
        }
        IamPlatform platform = iamPlatformService.getByCode(platformCode);
        if (platform == null) {
            return R.fail("平台不存在");
        }
        if (!Integer.valueOf(1).equals(platform.getStatus())) {
            return R.fail("平台已停用");
        }
        return R.ok(toDTO(platform));
    }

    @LoginIgnore
    @GetMapping("/user/{userId}/platform/{platformId}/authorized")
    public R<Boolean> isAuthorized(@PathVariable("userId") Long userId, @PathVariable("platformId") Long platformId) {
        R<?> denied = checkInternalToken();
        if (denied != null) {
            return R.fail("无权访问");
        }
        return R.ok(platformUserService.isAuthorized(userId, platformId));
    }

    @LoginIgnore
    @PostMapping("/user/{userId}/platform/{platformId}/authorize")
    public R<Boolean> authorize(@PathVariable("userId") Long userId, @PathVariable("platformId") Long platformId) {
        R<?> denied = checkInternalToken();
        if (denied != null) {
            return R.fail("无权访问");
        }
        platformUserService.authorize(userId, platformId);
        return R.ok(true);
    }

    @LoginIgnore
    @PostMapping("/user/{userId}/platform/{platformId}/revoke")
    public R<Boolean> revoke(@PathVariable("userId") Long userId, @PathVariable("platformId") Long platformId) {
        R<?> denied = checkInternalToken();
        if (denied != null) {
            return R.fail("无权访问");
        }
        platformUserService.revoke(userId, platformId);
        return R.ok(true);
    }

    private PlatformAuthDTO toDTO(IamPlatform p) {
        PlatformAuthDTO dto = new PlatformAuthDTO();
        dto.setPlatformId(p.getId());
        dto.setPlatformCode(p.getCode());
        dto.setPlatformName(p.getName());
        dto.setEnabled(true);
        return dto;
    }
}
