// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.controller;

import lombok.RequiredArgsConstructor;
import io.gitee.sandero.iam.application.aop.OperLog;
import io.gitee.sandero.iam.common.entity.IamOrg;
import io.gitee.sandero.iam.domain.service.IamOrgService;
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
import org.tools.bedrock.http.resp.R;
import org.tools.bedrock.exception.BusinessException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 组织管理接口（§1 统一身份/组织管理，iam_org）。
 * 端点为扁平列表，前端按 parent_id 自建树。
 */
@RestController
@RequestMapping("/api/v1/orgs")
@RequiredArgsConstructor
public class OrgController {

    private final IamOrgService iamOrgService;

    @GetMapping
    @RequiresPermission("idm:org:list")
    public R<ArrayList<IamOrg>> list() {
        return R.ok(new ArrayList<>(iamOrgService.listByPlatform(PlatformContextHolder.platformId())));
    }

    @PostMapping
    @RequiresPermission("idm:org:create")
    @OperLog(module = "组织管理", action = "新增组织")
    public R<IamOrg> create(@RequestBody IamOrg org) {
        org.setId(null);
        org.setPlatformId(PlatformContextHolder.platformId());
        org.setParentId(org.getParentId() == null ? 0L : org.getParentId());
        org.setStatus(org.getStatus() == null ? 1 : org.getStatus());
        org.setSort(org.getSort() == null ? 0 : org.getSort());
        iamOrgService.save(org);
        return R.ok(org);
    }

    @PutMapping("/{id}")
    @RequiresPermission("idm:org:update")
    @OperLog(module = "组织管理", action = "编辑组织")
    public R<Boolean> update(@PathVariable Long id, @RequestBody IamOrg org) {
        org.setId(id);
        // 禁止通过请求体改平台归属与审计字段（防止跨租户搬移组织或篡改时间戳）
        org.setPlatformId(null);
        org.setCreateTime(null);
        org.setUpdateTime(null);
        org.setDeleteTime(null);
        iamOrgService.updateById(org);
        return R.ok(true);
    }

    @DeleteMapping("/{id}")
    @RequiresPermission("idm:org:delete")
    @OperLog(module = "组织管理", action = "删除组织")
    public R<Boolean> delete(@PathVariable Long id) {
        Long platformId = PlatformContextHolder.platformId();
        List<IamOrg> children = iamOrgService.lambdaQuery()
                .eq(IamOrg::getPlatformId, platformId)
                .eq(IamOrg::getParentId, id)
                .isNull(IamOrg::getDeleteTime)
                .list();
        if (children != null && !children.isEmpty()) {
            throw new BusinessException("请先删除子组织");
        }
        iamOrgService.lambdaUpdate()
                .eq(IamOrg::getId, id)
                .set(IamOrg::getDeleteTime, LocalDateTime.now())
                .update();
        return R.ok(true);
    }
}
