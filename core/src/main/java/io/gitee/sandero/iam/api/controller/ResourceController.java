// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.controller;

import lombok.RequiredArgsConstructor;
import io.gitee.sandero.iam.application.aop.OperLog;
import io.gitee.sandero.iam.common.entity.IamResource;
import io.gitee.sandero.iam.domain.service.IamResourceService;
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

/**
 * 资源管理接口（iam_resource：目录/菜单/按钮/API/数据权限）。
 * 供前端「资源管理」页（res:resource:list）与「按钮/API/数据权限」子页按 type 过滤使用。
 */
@RestController
@RequestMapping("/api/v1/resources")
@RequiredArgsConstructor
public class ResourceController {

    private final IamResourceService iamResourceService;

    /**
     * @param type 可选：1=目录 2=菜单 3=按钮 4=API 5=数据权限；缺省返回全部
     */
    @GetMapping
    @RequiresPermission("res:resource:list")
    public R<PageResult<IamResource>> list(@RequestParam(defaultValue = "1") long page,
                                           @RequestParam(defaultValue = "20") long size,
                                           @RequestParam(required = false) Integer type) {
        Long platformId = PlatformContextHolder.platformId();
        Page<IamResource> p = iamResourceService.lambdaQuery()
                .eq(platformId != null, IamResource::getPlatformId, platformId)
                .eq(type != null, IamResource::getType, type)
                .isNull(IamResource::getDeleteTime)
                .orderByAsc(IamResource::getSort)
                .page(new Page<>(page, size));
        return R.ok(new PageResult<>(p.getRecords(), p.getTotal(), page, size));
    }

    @GetMapping("/{id}")
    @RequiresPermission("res:resource:list")
    public R<IamResource> detail(@PathVariable Long id) {
        return R.ok(iamResourceService.getById(id));
    }

    @PostMapping
    @RequiresPermission("res:resource:create")
    @OperLog(module = "资源管理", action = "新增资源")
    public R<IamResource> create(@RequestBody IamResource resource) {
        resource.setId(null);
        resource.setPlatformId(PlatformContextHolder.platformId());
        iamResourceService.save(resource);
        return R.ok(resource);
    }

    @PutMapping("/{id}")
    @RequiresPermission("res:resource:update")
    @OperLog(module = "资源管理", action = "编辑资源")
    public R<Boolean> update(@PathVariable Long id, @RequestBody IamResource resource) {
        resource.setId(id);
        // 禁止通过请求体改平台归属与审计字段：租户拦截器只追加 WHERE，不会从 SET 中移除 platform_id
        resource.setPlatformId(null);
        resource.setCreateTime(null);
        resource.setUpdateTime(null);
        resource.setDeleteTime(null);
        return R.ok(iamResourceService.updateById(resource));
    }

    @DeleteMapping("/{id}")
    @RequiresPermission("res:resource:delete")
    @OperLog(module = "资源管理", action = "删除资源")
    public R<Boolean> delete(@PathVariable Long id) {
        return R.ok(iamResourceService.removeById(id));
    }
}
