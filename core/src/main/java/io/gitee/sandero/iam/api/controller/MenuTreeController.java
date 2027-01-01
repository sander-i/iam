// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.controller;

import lombok.RequiredArgsConstructor;
import io.gitee.sandero.iam.common.entity.IamResource;
import io.gitee.sandero.iam.common.vo.MenuTreeNode;
import io.gitee.sandero.iam.domain.service.IamResourceService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.tools.bedrock.http.resp.R;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 菜单树接口（§3 GET /api/v1/menu/tree）。
 */
@RestController
@RequestMapping("/api/v1/menu")
@RequiredArgsConstructor
public class MenuTreeController {

    /** IAM 控制台自身平台 ID（设计 §3：/menu/tree 固定读该平台） */
    private static final long CONSOLE_PLATFORM_ID = 1L;

    private final IamResourceService iamResourceService;

    @GetMapping("/tree")
    public R<ArrayList<MenuTreeNode>> tree() {
        // IAM 控制台导航固定读 IAM_CONSOLE，与平台切换器（数据范围）解耦：
        // 切到其他平台后仍展示控制台自身菜单，避免出现本前端没有路由的平台业务菜单。
        List<IamResource> menus = iamResourceService.listMenus(CONSOLE_PLATFORM_ID);
        return R.ok(new ArrayList<>(buildTree(menus)));
    }

    private List<MenuTreeNode> buildTree(List<IamResource> resources) {
        Map<Long, MenuTreeNode> nodeMap = new LinkedHashMap<>();
        for (IamResource r : resources) {
            MenuTreeNode node = new MenuTreeNode();
            node.setId(r.getId());
            node.setParentId(r.getParentId());
            node.setName(r.getName());
            node.setCode(r.getCode());
            node.setType(r.getType());
            node.setPath(r.getPath());
            node.setComponent(r.getComponent());
            node.setIcon(r.getIcon());
            node.setSort(r.getSort());
            nodeMap.put(r.getId(), node);
        }
        List<MenuTreeNode> roots = new ArrayList<>();
        for (MenuTreeNode node : nodeMap.values()) {
            Long parentId = node.getParentId();
            if (parentId == null || parentId == 0L || !nodeMap.containsKey(parentId)) {
                roots.add(node);
            } else {
                nodeMap.get(parentId).getChildren().add(node);
            }
        }
        return roots;
    }
}
