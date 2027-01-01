// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.controller;

import lombok.RequiredArgsConstructor;
import io.gitee.sandero.iam.application.aop.OperLog;
import io.gitee.sandero.iam.common.entity.IamPlatform;
import io.gitee.sandero.iam.common.entity.IamUser;
import io.gitee.sandero.iam.domain.service.IamPlatformService;
import io.gitee.sandero.iam.domain.service.IamUserService;
import io.gitee.sandero.iam.domain.service.PlatformUserService;
import io.gitee.sandero.iam.infrastructure.context.PlatformContextHolder;
import io.gitee.sandero.iam.infrastructure.permission.RequiresPermission;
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
import org.tools.bedrock.http.resp.R;
import org.tools.bedrock.exception.BusinessException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 平台列表管理接口（§1 平台运营/平台列表，§10 停用/软删）。
 * 注：平台接入客户端走 iam_platform_client（§7.4）；此处保留平台主数据 CRUD。
 */
@RestController
@RequestMapping("/api/v1/platforms")
@RequiredArgsConstructor
public class PlatformController {

    /** 平台主数据/接入等运营写操作仅允许在 IAM 控制台平台（platform_id=1）上下文中执行。 */
    private static final long CONSOLE_PLATFORM_ID = 1L;


    private final IamPlatformService iamPlatformService;
    private final PlatformUserService platformUserService;
    private final IamUserService iamUserService;

    @GetMapping
    @RequiresPermission("plat:platform:list")
    public R<PageResult<IamPlatform>> list(@RequestParam(defaultValue = "1") long page,
                                           @RequestParam(defaultValue = "20") long size) {
        Page<IamPlatform> p = iamPlatformService.lambdaQuery()
                .isNull(IamPlatform::getDeleteTime)
                .orderByAsc(IamPlatform::getId)
                .page(new Page<>(page, size));
        return R.ok(new PageResult<>(p.getRecords(), p.getTotal(), page, size));
    }

    /** 新增平台（主数据；平台接入客户端另行创建）。 */
    @PostMapping
    @RequiresPermission("plat:platform:create")
    @OperLog(module = "平台管理", action = "新增平台")
    public R<IamPlatform> create(@RequestBody IamPlatform platform) {
        requireConsolePlatform();

        if (platform.getCode() == null || platform.getCode().trim().isEmpty()) {
            throw new BusinessException("平台编码不能为空");
        }
        if (iamPlatformService.getByCode(platform.getCode()) != null) {
            throw new BusinessException("平台编码已存在：" + platform.getCode());
        }
        platform.setId(null);
        platform.setStatus(platform.getStatus() == null ? 1 : platform.getStatus());
        platform.setType(platform.getType() == null ? 2 : platform.getType());
        platform.setSyncMode(platform.getSyncMode() == null ? 1 : platform.getSyncMode());
        iamPlatformService.save(platform);
        return R.ok(platform);
    }

    /** 停用/启用/编辑（status、name、sync_mode 等）。 */
    @PutMapping("/{id}")
    @RequiresPermission("plat:platform:update")
    @OperLog(module = "平台管理", action = "编辑平台")
    public R<Boolean> update(@PathVariable Long id, @RequestBody IamPlatform platform) {
        requireConsolePlatform();

        platform.setId(id);
        iamPlatformService.updateById(platform);
        return R.ok(true);
    }

    /** 停用：status=0（阻断登录/接入/授权，数据保留）。 */
    @PutMapping("/{id}/disable")
    @RequiresPermission("plat:platform:update")
    @OperLog(module = "平台管理", action = "停用平台")
    public R<Boolean> disable(@PathVariable Long id) {
        requireConsolePlatform();

        iamPlatformService.lambdaUpdate().eq(IamPlatform::getId, id).set(IamPlatform::getStatus, 0).update();
        return R.ok(true);
    }

    /** 软删：delete_time=now()（级联软删子表在 Service 层）。 */
    @DeleteMapping("/{id}")
    @RequiresPermission("plat:platform:delete")
    @OperLog(module = "平台管理", action = "删除平台")
    public R<Boolean> delete(@PathVariable Long id) {
        requireConsolePlatform();

        IamPlatform exist = iamPlatformService.getById(id);
        if (exist != null && Integer.valueOf(1).equals(exist.getType())) {
            throw new BusinessException("内置控制台平台不可删除");
        }
        iamPlatformService.lambdaUpdate()
                .eq(IamPlatform::getId, id)
                .set(IamPlatform::getDeleteTime, LocalDateTime.now())
                .update();
        return R.ok(true);
    }

    /** 平台下的用户列表（跨平台，返回全局用户档案）。 */
    @GetMapping("/{id}/users")
    @RequiresPermission("plat:platform:list")
    public R<ArrayList<IamUser>> users(@PathVariable Long id) {
        List<Long> userIds = platformUserService.listUserIds(id);
        if (userIds == null || userIds.isEmpty()) {
            return R.ok(new ArrayList<>());
        }
        return R.ok(new ArrayList<>(iamUserService.listByIds(userIds)));
    }

    /** 将用户加入平台（幂等）。 */
    @PostMapping("/{id}/users")
    @RequiresPermission("idm:user:assign")
    @OperLog(module = "平台管理", action = "加入用户")
    public R<Boolean> addUsers(@PathVariable Long id, @RequestBody List<Long> userIds) {
        requireConsolePlatform();

        for (Long userId : userIds == null ? Collections.<Long>emptyList() : userIds) {
            if (userId != null) {
                platformUserService.addUser(id, userId);
            }
        }
        return R.ok(true);
    }

    /** 将用户移出平台（软删关系）。 */
    @DeleteMapping("/{id}/users")
    @RequiresPermission("idm:user:assign")
    @OperLog(module = "平台管理", action = "移出用户")
    public R<Boolean> removeUsers(@PathVariable Long id, @RequestBody List<Long> userIds) {
        requireConsolePlatform();

        for (Long userId : userIds == null ? Collections.<Long>emptyList() : userIds) {
            if (userId != null) {
                platformUserService.removeUser(id, userId);
            }
        }
        return R.ok(true);
    }
    /** 非 IAM 控制台平台上下文时拒绝写操作。 */
    private void requireConsolePlatform() {
        Long pid = PlatformContextHolder.platformId();
        if (pid == null || pid != CONSOLE_PLATFORM_ID) {
            throw new BusinessException("平台数据仅允许在 IAM 控制台平台下操作");
        }
    }
}
