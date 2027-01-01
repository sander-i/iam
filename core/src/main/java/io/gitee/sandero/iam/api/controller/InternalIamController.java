// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.api.controller;

import com.baomidou.kisso.annotation.LoginIgnore;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import io.gitee.sandero.iam.common.entity.IamPlatform;
import io.gitee.sandero.iam.common.entity.IamUser;
import io.gitee.sandero.iam.common.entity.IamResource;
import io.gitee.sandero.iam.common.vo.IamNavigationVO;
import io.gitee.sandero.iam.common.vo.IamUserBriefVO;
import io.gitee.sandero.iam.common.vo.MenuTreeNode;
import io.gitee.sandero.iam.common.vo.PageResult;
import io.gitee.sandero.iam.domain.service.IamPlatformService;
import io.gitee.sandero.iam.domain.service.PermissionService;
import io.gitee.sandero.iam.domain.service.PlatformUserService;
import io.gitee.sandero.iam.infrastructure.repository.IamResourceMapper;
import io.gitee.sandero.iam.infrastructure.repository.IamUserMapper;
import io.gitee.sandero.iam.infrastructure.security.SuperAdminResolver;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.tools.bedrock.http.resp.R;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 内部 IAM 导航接口：供接入平台（Guard 等）在不持有 AM 登录态时，
 * 按 userId + platformId 拉取该用户的菜单树与权限码。
 * 仅内部令牌保护，用户身份由接入平台自身的登录态保证。
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/internal/iam")
@RequiredArgsConstructor
public class InternalIamController {

    private final IamPlatformService iamPlatformService;
    private final PlatformUserService platformUserService;
    private final PermissionService permissionService;
    private final IamResourceMapper iamResourceMapper;
    private final IamUserMapper iamUserMapper;
    private final SuperAdminResolver superAdminResolver;

    @Value("${iam.platform-auth.internal-token:change-me-internal-token}")
    private String internalToken;

    @Autowired
    private HttpServletRequest request;

    @LoginIgnore
    @GetMapping("/navigation")
    public R<IamNavigationVO> navigation(@RequestParam("platformId") Long platformId,
                                         @RequestParam("userId") Long userId,
                                         @RequestParam(value = "account", required = false) String account) {
        String token = request.getHeader("X-Internal-Token");
        if (token == null || !token.equals(internalToken)) {
            log.warn("内部 IAM 导航接口令牌校验失败");
            return R.fail("无权访问");
        }

        IamPlatform platform = iamPlatformService.getById(platformId);
        if (platform == null || !Integer.valueOf(1).equals(platform.getStatus())) {
            return R.fail("平台不存在或已停用");
        }

        boolean superAdmin = superAdminResolver.isSuperAdmin(userId, account);
        if (!superAdmin && !platformUserService.isAuthorized(userId, platformId)) {
            return R.fail("用户无权访问该平台");
        }

        List<IamResource> resources = iamResourceMapper.selectByPlatformNoTenant(platformId);
        Set<String> permissions = superAdmin
                ? collectAllPermissionCodes(resources)
                : permissionService.loadUserPermissions(userId, platformId);

        List<IamResource> allowed = superAdmin
                ? filterMenus(resources)
                : filterMenusByPermissions(resources, permissions);

        IamNavigationVO navigation = new IamNavigationVO();
        navigation.setMenus(buildTree(allowed));
        navigation.setPermissions(new LinkedHashSet<>(permissions));
        navigation.setSuperAdmin(superAdmin);
        return R.ok(navigation);
    }

    /**
     * 供接入平台按 ID 批量解析用户名，或按关键词搜索可选授权用户。
     */
    @LoginIgnore
    @GetMapping("/users")
    public R<PageResult<IamUserBriefVO>> users(@RequestParam(value = "ids", required = false) List<Long> ids,
                                               @RequestParam(value = "keyword", required = false) String keyword,
                                               @RequestParam(value = "pageIndex", defaultValue = "1") long pageIndex,
                                               @RequestParam(value = "pageSize", defaultValue = "20") long pageSize) {
        String token = request.getHeader("X-Internal-Token");
        if (token == null || !token.equals(internalToken)) {
            log.warn("内部 IAM 用户查询接口令牌校验失败");
            return R.fail("无权访问");
        }

        LambdaQueryWrapper<IamUser> wrapper = new LambdaQueryWrapper<>();
        if (ids != null && !ids.isEmpty()) {
            wrapper.in(IamUser::getId, ids);
        }
        if (keyword != null && !keyword.isBlank()) {
            String value = keyword.trim();
            wrapper.and(w -> w.like(IamUser::getUserNo, value).or().like(IamUser::getRealName, value));
        }
        wrapper.orderByAsc(IamUser::getId);

        Page<IamUser> page = iamUserMapper.selectPage(new Page<>(pageIndex, pageSize), wrapper);
        List<IamUserBriefVO> list = new ArrayList<>();
        for (IamUser user : page.getRecords()) {
            IamUserBriefVO vo = new IamUserBriefVO();
            vo.setId(user.getId());
            vo.setUserNo(user.getUserNo());
            vo.setRealName(user.getRealName());
            vo.setStatus(user.getStatus());
            list.add(vo);
        }
        return R.ok(new PageResult<>(list, page.getTotal(), pageIndex, pageSize));
    }

    private Set<String> collectAllPermissionCodes(List<IamResource> resources) {
        Set<String> codes = new LinkedHashSet<>();
        for (IamResource resource : resources) {
            Integer type = resource.getType();
            if (type != null && type >= 2 && type <= 5
                    && Integer.valueOf(1).equals(resource.getStatus())
                    && resource.getCode() != null && !resource.getCode().isBlank()) {
                codes.add(resource.getCode());
            }
        }
        return codes;
    }

    private List<IamResource> filterMenus(List<IamResource> resources) {
        List<IamResource> result = new ArrayList<>();
        for (IamResource resource : resources) {
            if (isVisibleMenu(resource)) {
                result.add(resource);
            }
        }
        return result;
    }

    /**
     * 非超管：只保留已授权菜单（type=2），并向上补齐其祖先目录。
     */
    private List<IamResource> filterMenusByPermissions(List<IamResource> resources, Set<String> permissions) {
        Map<Long, IamResource> byId = new HashMap<>();
        for (IamResource resource : resources) {
            if (resource.getId() != null) {
                byId.put(resource.getId(), resource);
            }
        }

        Set<Long> keep = new HashSet<>();
        for (IamResource resource : resources) {
            if (!isVisibleMenu(resource) || !Integer.valueOf(2).equals(resource.getType())) {
                continue;
            }
            if (resource.getCode() == null || !permissions.contains(resource.getCode())) {
                continue;
            }
            Long currentId = resource.getId();
            while (currentId != null && currentId != 0L && keep.add(currentId)) {
                IamResource current = byId.get(currentId);
                currentId = current == null ? null : current.getParentId();
            }
        }

        List<IamResource> result = new ArrayList<>();
        for (IamResource resource : resources) {
            if (resource.getId() != null && keep.contains(resource.getId())) {
                result.add(resource);
            }
        }
        return result;
    }

    private boolean isVisibleMenu(IamResource resource) {
        Integer type = resource.getType();
        return type != null && (type == 1 || type == 2)
                && Integer.valueOf(1).equals(resource.getVisible())
                && Integer.valueOf(1).equals(resource.getStatus());
    }

    private List<MenuTreeNode> buildTree(List<IamResource> resources) {
        Map<Long, MenuTreeNode> nodeMap = new LinkedHashMap<>();
        for (IamResource resource : resources) {
            MenuTreeNode node = new MenuTreeNode();
            node.setId(resource.getId());
            node.setParentId(resource.getParentId());
            node.setName(resource.getName());
            node.setCode(resource.getCode());
            node.setType(resource.getType());
            node.setPath(resource.getPath());
            node.setComponent(resource.getComponent());
            node.setIcon(resource.getIcon());
            node.setSort(resource.getSort());
            nodeMap.put(resource.getId(), node);
        }

        List<MenuTreeNode> roots = new ArrayList<>();
        for (MenuTreeNode node : nodeMap.values()) {
            Long parentId = node.getParentId();
            MenuTreeNode parent = parentId == null ? null : nodeMap.get(parentId);
            if (parent == null) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }
}