// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.controller;

import lombok.RequiredArgsConstructor;
import io.gitee.sandero.iam.application.aop.OperLog;
import io.gitee.sandero.iam.common.entity.IamResource;
import io.gitee.sandero.iam.common.entity.IamRole;
import io.gitee.sandero.iam.domain.service.IamResourceService;
import io.gitee.sandero.iam.domain.service.IamRoleResourceService;
import io.gitee.sandero.iam.domain.service.IamRoleService;
import io.gitee.sandero.iam.domain.service.IamUserRoleService;
import io.gitee.sandero.iam.infrastructure.context.PlatformContextHolder;
import io.gitee.sandero.iam.infrastructure.permission.RequiresPermission;
import io.gitee.sandero.iam.infrastructure.repository.IamResourceMapper;
import io.gitee.sandero.iam.infrastructure.repository.IamRoleMapper;
import io.gitee.sandero.iam.infrastructure.repository.IamRoleResourceMapper;
import io.gitee.sandero.iam.infrastructure.util.CsvUtil;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.tools.bedrock.exception.BusinessException;
import org.tools.bedrock.http.resp.R;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 平台资源同步接口。
 * 把内置控制台平台（platform_id=1）的资源定义复制到目标平台，
 * 幂等跳过已存在项，重映射 parent_id，同步默认角色及授权。
 * 同步范围：目录(1)/菜单(2)/按钮(3)，过滤 API(4)/数据权限(5)；
 * 同步控制台默认角色(is_default=1)到目标平台。
 */
@RestController
@RequestMapping("/api/v1/platform/resource")
@RequiredArgsConstructor
public class PlatformResourceSyncController {

    /** 平台资源同步写操作仅允许在 IAM 控制台平台（platform_id=1）上下文中执行。 */
    private static final long CONSOLE_PLATFORM_ID = 1L;

    private final IamResourceService iamResourceService;
    private final IamResourceMapper iamResourceMapper;
    private final IamRoleMapper iamRoleMapper;
    private final IamRoleService iamRoleService;
    private final IamRoleResourceService iamRoleResourceService;
    private final IamRoleResourceMapper iamRoleResourceMapper;
    private final IamUserRoleService iamUserRoleService;

    @PostMapping("/sync")
    @RequiresPermission("plat:resource:sync:trigger")
    @OperLog(module = "平台资源同步", action = "触发同步")
    public R<LinkedHashMap<String, Object>> sync() {
        // 目标平台由请求上下文（X-Platform-Id）决定；控制台资源为跨平台读取，
        // 仅允许超级管理员触发，避免普通平台管理员复制控制台资源定义。
        if (!PlatformContextHolder.isSuperAdmin()) {
            throw new BusinessException("仅超级管理员可触发平台资源同步");
        }
        Long target = PlatformContextHolder.platformId();
        if (target == null) {
            throw new BusinessException("请在具体平台下触发同步（缺少 X-Platform-Id）");
        }
        if (target.equals(CONSOLE_PLATFORM_ID)) {
            throw new BusinessException("当前即为控制台平台，无需同步");
        }

        LinkedHashMap<String, Object> result = new LinkedHashMap<>();
        result.put("sourcePlatformId", CONSOLE_PLATFORM_ID);
        result.put("targetPlatformId", target);
        result.putAll(syncResources(target));
        result.putAll(syncDefaultRoles(target));
        return R.ok(result);
    }

    /** 收集 平台运营(plat) 根节点及其全部子孙 id（同步时整体排除）。 */
    private Set<Long> collectPlatSubtreeIds(List<IamResource> src) {
        Set<Long> excluded = new HashSet<>();
        List<Long> frontier = src.stream()
                .filter((r) -> "plat".equals(r.getCode()))
                .map(IamResource::getId)
                .toList();
        while (!frontier.isEmpty()) {
            excluded.addAll(frontier);
            List<Long> current = frontier;
            frontier = src.stream()
                    .filter((r) -> r.getParentId() != null && current.contains(r.getParentId())
                            && !excluded.contains(r.getId()))
                    .map(IamResource::getId)
                    .toList();
        }
        return excluded;
    }

    private Map<String, Object> syncResources(Long target) {
        List<IamResource> src = iamResourceMapper.selectByPlatformNoTenant(CONSOLE_PLATFORM_ID);
        List<IamResource> tgt = iamResourceMapper.selectByPlatformNoTenant(target);

        // 过滤 平台运营(plat) 目录及其全部子孙 + 只保留 目录/菜单/按钮(1,2,3)
        Set<Long> excludedIds = collectPlatSubtreeIds(src);
        List<IamResource> srcFiltered = src.stream()
                .filter((r) -> r.getType() != null && r.getType() >= 1 && r.getType() <= 3
                        && !excludedIds.contains(r.getId()))
                .toList();
        Map<String, Long> existByCode = new HashMap<>();
        for (IamResource r : tgt) {
            if (r.getCode() != null) {
                existByCode.put(r.getCode(), r.getId());
            }
        }

        Map<Long, Long> idMap = new HashMap<>();
        List<IamResource[]> pairs = new ArrayList<>();
        int created = 0;
        int skipped = 0;

        for (IamResource r : srcFiltered) {
            Long existId = r.getCode() == null ? null : existByCode.get(r.getCode());
            if (existId != null) {
                idMap.put(r.getId(), existId);
                skipped++;
                continue;
            }
            IamResource copy = new IamResource();
            copy.setPlatformId(target);
            copy.setParentId(0L);
            copy.setName(r.getName());
            copy.setType(r.getType());
            copy.setCode(r.getCode());
            copy.setPath(r.getPath());
            copy.setComponent(r.getComponent());
            copy.setApiMethod(r.getApiMethod());
            copy.setApiPath(r.getApiPath());
            copy.setIcon(r.getIcon());
            copy.setSort(r.getSort());
            copy.setVisible(r.getVisible());
            copy.setStatus(r.getStatus());
            iamResourceService.save(copy);
            idMap.put(r.getId(), copy.getId());
            pairs.add(new IamResource[]{r, copy});
            created++;
        }

        // 第二遍：修正父子关系 + 重组排序（间隔 10 位，预留插入空位）
        int order = 10;
        for (IamResource[] pr : pairs) {
            IamResource s = pr[0];
            IamResource c = pr[1];
            Long newParent = s.getParentId() == null || s.getParentId() == 0L
                    ? 0L : idMap.getOrDefault(s.getParentId(), 0L);
            c.setParentId(newParent);
            c.setSort(order);
            iamResourceService.updateById(c);
            order += 10;
        }

        Map<String, Object> r = new LinkedHashMap<>();
        r.put("resourceCreated", created);
        r.put("resourceSkipped", skipped);
        r.put("resourceTotal", srcFiltered.size());
        return r;
    }

    private Map<String, Object> syncDefaultRoles(Long target) {
        List<IamRole> srcRoles = iamRoleMapper.selectDefaultByPlatform(CONSOLE_PLATFORM_ID);
        List<IamRole> tgtRoles = iamRoleMapper.selectDefaultByPlatform(target);
        Map<String, Long> tgtRoleByCode = new HashMap<>();
        for (IamRole r : tgtRoles) {
            tgtRoleByCode.put(r.getCode(), r.getId());
        }

        int roleCreated = 0;
        int roleSkipped = 0;
        int resourceGranted = 0;

        for (IamRole srcRole : srcRoles) {
            Long existId = tgtRoleByCode.get(srcRole.getCode());
            Long tgtRoleId;

            if (existId != null) {
                tgtRoleId = existId;
                roleSkipped++;
            } else {
                IamRole copy = new IamRole();
                copy.setPlatformId(target);
                copy.setName(srcRole.getName());
                copy.setCode(srcRole.getCode());
                copy.setDataScope(srcRole.getDataScope());
                copy.setIsDefault(srcRole.getIsDefault() != null ? srcRole.getIsDefault() : 0);
                copy.setStatus(srcRole.getStatus() != null ? srcRole.getStatus() : 1);
                iamRoleService.save(copy);
                tgtRoleId = copy.getId();
                roleCreated++;
            }

            // 查询控制台默认角色的授权资源列表（跨平台读取，须绕过租户拦截器）
            List<Long> srcResourceIds = iamRoleResourceMapper
                    .selectResourceIdsNoTenant(CONSOLE_PLATFORM_ID, srcRole.getId());

            // 构建源+目标平台全部资源的 code 索引，按 code 匹配授权
            List<IamResource> tgtResources = iamResourceMapper.selectByPlatformNoTenant(target);
            Map<String, Long> tgtResourceByCode = new HashMap<>();
            for (IamResource r : tgtResources) {
                if (r.getCode() != null) {
                    tgtResourceByCode.put(r.getCode(), r.getId());
                }
            }
            List<IamResource> srcResources = iamResourceMapper.selectByPlatformNoTenant(CONSOLE_PLATFORM_ID);
            Map<Long, String> srcResourceCode = new HashMap<>();
            for (IamResource r : srcResources) {
                srcResourceCode.put(r.getId(), r.getCode());
            }

            List<Long> matchedTgtIds = new ArrayList<>();
            for (Long srcResId : srcResourceIds) {
                String code = srcResourceCode.get(srcResId);
                if (code != null && tgtResourceByCode.containsKey(code)) {
                    matchedTgtIds.add(tgtResourceByCode.get(code));
                }
            }

            if (!matchedTgtIds.isEmpty()) {
                iamRoleResourceService.grantResources(target, tgtRoleId, matchedTgtIds);
                resourceGranted += matchedTgtIds.size();
            }
        }

        Map<String, Object> r = new LinkedHashMap<>();
        r.put("roleCreated", roleCreated);
        r.put("roleSkipped", roleSkipped);
        r.put("resourceGranted", resourceGranted);
        return r;
    }

    @GetMapping("/sync/export")
    @RequiresPermission("plat:resource:sync:export")
    public ResponseEntity<byte[]> export() {
        Long platformId = PlatformContextHolder.platformId();
        List<IamResource> list = iamResourceService.lambdaQuery()
                .eq(platformId != null, IamResource::getPlatformId, platformId)
                .isNull(IamResource::getDeleteTime)
                .orderByAsc(IamResource::getSort)
                .list();
        StringBuilder sb = new StringBuilder();
        sb.append("ID,父ID,类型,名称,标识,路由,组件,方法,接口路径,排序,状态\n");
        for (IamResource r : list) {
            sb.append(CsvUtil.cell(r.getId())).append(',')
                    .append(CsvUtil.cell(r.getParentId())).append(',')
                    .append(CsvUtil.cell(typeText(r.getType()))).append(',')
                    .append(CsvUtil.cell(r.getName())).append(',')
                    .append(CsvUtil.cell(r.getCode())).append(',')
                    .append(CsvUtil.cell(r.getPath())).append(',')
                    .append(CsvUtil.cell(r.getComponent())).append(',')
                    .append(CsvUtil.cell(r.getApiMethod())).append(',')
                    .append(CsvUtil.cell(r.getApiPath())).append(',')
                    .append(CsvUtil.cell(r.getSort())).append(',')
                    .append(CsvUtil.cell(r.getStatus())).append('\n');
        }
        return CsvUtil.file("platform-resources-" + platformId + ".csv", sb.toString());
    }

    private static String typeText(Integer t) {
        if (t == null) return "";
        return switch (t) {
            case 1 -> "目录";
            case 2 -> "菜单";
            case 3 -> "按钮";
            case 4 -> "API";
            case 5 -> "数据权限";
            default -> String.valueOf(t);
        };
    }
}