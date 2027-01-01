-- ============================================================================
-- 【已废弃】本文件已被 am/db/schema.sql + am/db/init-data.sql 取代（IAM 控制台重构）
-- 保留仅作历史参考，请勿再用于初始化数据库。
-- 依据：docs/iam-refactor.md v1.1 + docs/iam-refactor-analysis.md
-- ============================================================================

-- ============================================================================
-- 初始化数据脚本 v1.2
-- 说明：创建默认管理员账号、角色、菜单、权限及关联关系
--       包含平台资源管理初始化数据
--       执行前会先清理所有现有数据，确保干净初始化
-- ============================================================================

USE am;

-- ============================================================================
-- 第1步：清理所有现有数据（按外键依赖逆序删除）
-- ============================================================================

-- 临时禁用外键检查（允许按任意顺序清空表）
SET FOREIGN_KEY_CHECKS = 0;

-- 清理平台资源关联数据
TRUNCATE TABLE `platform_association`;

-- 清理角色关联数据
TRUNCATE TABLE `role_permission`;
TRUNCATE TABLE `role_menu`;

-- 清理用户关联数据
TRUNCATE TABLE `rel_user_role`;
TRUNCATE TABLE `rel_user_platform`;
TRUNCATE TABLE `rel_user_community_account`;
TRUNCATE TABLE `rel_user_community`;

-- 清理基础业务数据
TRUNCATE TABLE `permission`;
TRUNCATE TABLE `menu`;
TRUNCATE TABLE `role`;
TRUNCATE TABLE `user`;
TRUNCATE TABLE `platform`;
TRUNCATE TABLE `account`;

-- 清理其他表（如果存在数据）
TRUNCATE TABLE `sys_code_item`;
TRUNCATE TABLE `rel_platform_code`;
TRUNCATE TABLE `community`;
TRUNCATE TABLE `business_log`;
TRUNCATE TABLE `request_log`;
TRUNCATE TABLE `sys_code_type`;
TRUNCATE TABLE `config_field`;
TRUNCATE TABLE `query_condition`;
TRUNCATE TABLE `config_table`;
TRUNCATE TABLE `audit_log`;

-- 恢复外键检查
SET FOREIGN_KEY_CHECKS = 1;

-- 注意：TRUNCATE TABLE 会自动重置自增ID，无需单独执行 ALTER TABLE

-- ============================================================================
-- 第2步：初始化基础数据
-- ============================================================================

-- 1. 创建默认账号
INSERT INTO `account`(id, account, password, status)
VALUES (1, 'admin', '<set-your-own-bcrypt-hash>', 1);

-- 2. 创建默认角色
INSERT INTO `role`(id, code, name, memo, status)
VALUES 
    (1, 'ADMIN', '超级管理员', '系统超级管理员，拥有所有权限', 1),
    (2, 'GUEST', '游客', '新注册用户默认角色，拥有基本浏览权限', 1);

-- 3. 创建默认用户（关联账号）
INSERT INTO `user`(id, account_id, name, email, status)
VALUES (1, 1, 'admin', 'admin@example.com', 1);

-- 4. 创建默认平台
INSERT INTO `platform`(id, code, name, type, app_id, app_secret, status, memo)
VALUES (1, 'am', '账号管理平台', 1, '1', null, 1, '系统默认平台');

-- ============================================================================
-- 第3步：初始化菜单和权限
-- ============================================================================

-- 5. 创建菜单
INSERT INTO `menu`(id, pid, type, icon, name, path, component, sort, status)
VALUES 
    -- 一级菜单
    (1, NULL, 0, 'Dashboard', '仪表盘', '/dashboard', '@/views/dashboard/index.vue', 1, 1),
    (2, NULL, 0, 'System', '系统管理', '/system', NULL, 2, 1),
    
    -- 系统管理子菜单
    (3, 2, 1, 'User', '用户管理', '/system/user', '@/views/system/user/index.vue', 1, 1),
    (8, 2, 1, 'Account', '账号管理', '/system/account', '@/views/system/account/index.vue', 2, 1),
    (4, 2, 1, 'Role', '角色管理', '/system/role', '@/views/system/role/index.vue', 3, 1),
    (5, 2, 1, 'Menu', '菜单管理', '/system/menu', '@/views/system/menu/index.vue', 4, 1),
    (6, 2, 1, 'Permission', '权限管理', '/system/permission', '@/views/system/permission/index.vue', 5, 1),
    (7, 2, 1, 'Platform', '平台管理', '/system/platform', '@/views/system/platform/index.vue', 6, 1),
    (9, 2, 1, 'PlatformResource', '平台资源管理', '/system/platform-resource', '@/views/system/platform-resource/index.vue', 7, 1);

-- 6. 创建权限
INSERT INTO `permission`(id, type, apply_scope, name, code, menu_id, api_method, api_path, status)
VALUES 
    -- 仪表盘权限
    (1, 1, 1, '仪表盘访问', 'dashboard:view', 1, 'GET', '/dashboard', 1),
    
    -- 用户管理权限
    (2, 1, 1, '用户管理访问', 'user:view', 3, 'GET', '/users', 1),
    (3, 2, 3, '用户创建', 'user:create', 3, 'POST', '/users', 1),
    (4, 2, 3, '用户更新', 'user:update', 3, 'PUT', '/users/{id}', 1),
    (5, 2, 3, '用户删除', 'user:delete', 3, 'DELETE', '/users/{id}', 1),
    (6, 2, 3, '用户查询', 'user:query', 3, 'GET', '/users/{id}', 1),
    
    -- 角色管理权限
    (7, 1, 1, '角色管理访问', 'role:view', 4, 'GET', '/roles', 1),
    (8, 2, 3, '角色创建', 'role:create', 4, 'POST', '/roles', 1),
    (9, 2, 3, '角色更新', 'role:update', 4, 'PUT', '/roles/{id}', 1),
    (10, 2, 3, '角色删除', 'role:delete', 4, 'DELETE', '/roles/{id}', 1),
    (11, 2, 3, '角色查询', 'role:query', 4, 'GET', '/roles/{id}', 1),
    (12, 2, 3, '角色权限分配', 'role:permission:assign', 4, 'POST', '/roles/{roleId}/permissions', 1),
    
    -- 菜单管理权限
    (13, 1, 1, '菜单管理访问', 'menu:view', 5, 'GET', '/menus', 1),
    (14, 2, 3, '菜单创建', 'menu:create', 5, 'POST', '/menus', 1),
    (15, 2, 3, '菜单更新', 'menu:update', 5, 'PUT', '/menus/{id}', 1),
    (16, 2, 3, '菜单删除', 'menu:delete', 5, 'DELETE', '/menus/{id}', 1),
    (17, 2, 3, '菜单查询', 'menu:query', 5, 'GET', '/menus/{id}', 1),
    
    -- 权限管理权限
    (18, 1, 1, '权限管理访问', 'permission:view', 6, 'GET', '/permissions', 1),
    (19, 2, 3, '权限创建', 'permission:create', 6, 'POST', '/permissions', 1),
    (20, 2, 3, '权限更新', 'permission:update', 6, 'PUT', '/permissions/{id}', 1),
    (21, 2, 3, '权限删除', 'permission:delete', 6, 'DELETE', '/permissions/{id}', 1),
    (22, 2, 3, '权限查询', 'permission:query', 6, 'GET', '/permissions/{id}', 1),
    
    -- 平台管理权限
    (23, 1, 1, '平台管理访问', 'platform:view', 7, 'GET', '/platforms', 1),
    (24, 2, 3, '平台创建', 'platform:create', 7, 'POST', '/platforms', 1),
    (25, 2, 3, '平台更新', 'platform:update', 7, 'PUT', '/platforms/{id}', 1),
    (26, 2, 3, '平台删除', 'platform:delete', 7, 'DELETE', '/platforms/{id}', 1),
    (27, 2, 3, '平台查询', 'platform:query', 7, 'POST', '/platforms/page', 1),
    (28, 2, 3, '平台详情', 'platform:detail', 7, 'GET', '/platforms/{id}', 1),
    
    -- 账号管理权限
    (29, 1, 1, '账号管理访问', 'account:view', 8, 'GET', '/accounts', 1),
    (30, 2, 3, '账号创建', 'account:create', 8, 'POST', '/accounts', 1),
    (31, 2, 3, '账号更新', 'account:update', 8, 'PUT', '/accounts', 1),
    (32, 2, 3, '账号删除', 'account:delete', 8, 'DELETE', '/accounts/{id}', 1),
    (33, 2, 3, '账号查询', 'account:query', 8, 'POST', '/accounts/page', 1),
    (34, 2, 3, '密码重置', 'account:reset-password', 8, 'POST', '/accounts/{id}/reset-password', 1),
    (35, 2, 3, '修改密码', 'account:change-password', 8, 'PUT', '/accounts/changePassword', 1),
    (36, 2, 3, '修改状态', 'account:alter-status', 8, 'PUT', '/accounts/alterStatus', 1),
    
    -- 平台资源管理权限
    (37, 1, 1, '平台资源管理访问', 'platform:resource:query', 9, 'GET', '/platforms/{platformId}/resources/summary', 1),
    
    -- 平台资源-用户管理权限
    (38, 2, 3, '关联用户到平台', 'platform:resource:user:associate', 9, 'POST', '/platforms/{platformId}/resources/users', 1),
    (39, 2, 3, '批量关联用户', 'platform:resource:user:associate:batch', 9, 'POST', '/platforms/{platformId}/resources/users/batch', 1),
    (40, 2, 3, '取消用户关联', 'platform:resource:user:disassociate', 9, 'DELETE', '/platforms/{platformId}/resources/users', 1),
    (41, 2, 3, '批量取消用户关联', 'platform:resource:user:disassociate:batch', 9, 'DELETE', '/platforms/{platformId}/resources/users/batch', 1),
    (42, 2, 3, '查询平台用户', 'platform:resource:user:query', 9, 'GET', '/platforms/{platformId}/resources/users', 1),
    
    -- 平台资源-角色管理权限
    (43, 2, 3, '关联角色到平台', 'platform:resource:role:associate', 9, 'POST', '/platforms/{platformId}/resources/roles', 1),
    (44, 2, 3, '批量关联角色', 'platform:resource:role:associate:batch', 9, 'POST', '/platforms/{platformId}/resources/roles/batch', 1),
    (45, 2, 3, '取消角色关联', 'platform:resource:role:disassociate', 9, 'DELETE', '/platforms/{platformId}/resources/roles', 1),
    (46, 2, 3, '批量取消角色关联', 'platform:resource:role:disassociate:batch', 9, 'DELETE', '/platforms/{platformId}/resources/roles/batch', 1),
    (47, 2, 3, '查询平台角色', 'platform:resource:role:query', 9, 'GET', '/platforms/{platformId}/resources/roles', 1),
    
    -- 平台资源-菜单管理权限
    (48, 2, 3, '关联菜单到平台', 'platform:resource:menu:associate', 9, 'POST', '/platforms/{platformId}/resources/menus', 1),
    (49, 2, 3, '批量关联菜单', 'platform:resource:menu:associate:batch', 9, 'POST', '/platforms/{platformId}/resources/menus/batch', 1),
    (50, 2, 3, '取消菜单关联', 'platform:resource:menu:disassociate', 9, 'DELETE', '/platforms/{platformId}/resources/menus', 1),
    (51, 2, 3, '批量取消菜单关联', 'platform:resource:menu:disassociate:batch', 9, 'DELETE', '/platforms/{platformId}/resources/menus/batch', 1),
    (52, 2, 3, '查询平台菜单', 'platform:resource:menu:query', 9, 'GET', '/platforms/{platformId}/resources/menus', 1),
    
    -- 平台资源-权限管理权限
    (53, 2, 3, '关联权限到平台', 'platform:resource:permission:associate', 9, 'POST', '/platforms/{platformId}/resources/permissions', 1),
    (54, 2, 3, '批量关联权限', 'platform:resource:permission:associate:batch', 9, 'POST', '/platforms/{platformId}/resources/permissions/batch', 1),
    (55, 2, 3, '取消权限关联', 'platform:resource:permission:disassociate', 9, 'DELETE', '/platforms/{platformId}/resources/permissions', 1),
    (56, 2, 3, '批量取消权限关联', 'platform:resource:permission:disassociate:batch', 9, 'DELETE', '/platforms/{platformId}/resources/permissions/batch', 1),
    (57, 2, 3, '查询平台权限', 'platform:resource:permission:query', 9, 'GET', '/platforms/{platformId}/resources/permissions', 1);

-- ============================================================================
-- 第4步：建立关联关系
-- ============================================================================

-- 7. 用户-角色关联
INSERT INTO `rel_user_role`(user_id, role_id)
VALUES (1, 1);

-- 8. 用户-平台授权（授权默认平台）
INSERT INTO `rel_user_platform`(user_id, platform_id, empower)
VALUES (1, 1, 1);

-- 9. 角色-菜单关联（管理员可见所有菜单）
INSERT INTO `role_menu`(role_id, menu_id)
VALUES 
    (1, 1), (1, 2), (1, 3), (1, 4), (1, 5), (1, 6), (1, 7), (1, 8), (1, 9);

-- 9.1 角色-菜单关联（游客角色仅可见基本菜单）
INSERT INTO `role_menu`(role_id, menu_id)
VALUES 
    (2, 1),   -- 仪表盘
    (2, 2),   -- 系统管理
    (2, 3),   -- 用户管理
    (2, 4),   -- 角色管理
    (2, 5),   -- 菜单管理
    (2, 6),   -- 权限管理
    (2, 7),   -- 平台管理
    (2, 8),   -- 账号管理
    (2, 9);   -- 平台资源管理

-- 10. 角色-权限关联（管理员拥有所有权限）
INSERT INTO `role_permission`(role_id, permission_id)
VALUES 
    (1, 1), (1, 2), (1, 3), (1, 4), (1, 5), (1, 6),
    (1, 7), (1, 8), (1, 9), (1, 10), (1, 11), (1, 12),
    (1, 13), (1, 14), (1, 15), (1, 16), (1, 17),
    (1, 18), (1, 19), (1, 20), (1, 21), (1, 22),
    (1, 23), (1, 24), (1, 25), (1, 26), (1, 27), (1, 28),
    (1, 29), (1, 30), (1, 31), (1, 32), (1, 33), (1, 34), (1, 35), (1, 36),
    (1, 37), (1, 38), (1, 39), (1, 40), (1, 41), (1, 42),
    (1, 43), (1, 44), (1, 45), (1, 46), (1, 47),
    (1, 48), (1, 49), (1, 50), (1, 51), (1, 52),
    (1, 53), (1, 54), (1, 55), (1, 56), (1, 57);

-- 10.1 角色-权限关联（游客角色仅拥有基本浏览权限）
INSERT INTO `role_permission`(role_id, permission_id)
VALUES 
    -- 仪表盘访问
    (2, 1),
    -- 用户管理访问（只读）
    (2, 2), (2, 6),
    -- 角色管理访问（只读）
    (2, 7), (2, 11),
    -- 菜单管理访问（只读）
    (2, 13), (2, 17),
    -- 权限管理访问（只读）
    (2, 18), (2, 22),
    -- 平台管理访问（只读）
    (2, 23), (2, 27), (2, 28),
    -- 账号管理访问（只读）
    (2, 29), (2, 33),
    -- 平台资源管理访问（只读）
    (2, 37),
    -- 平台资源-用户查询
    (2, 42),
    -- 平台资源-角色查询
    (2, 47),
    -- 平台资源-菜单查询
    (2, 52),
    -- 平台资源-权限查询
    (2, 57);

-- ============================================================================
-- 第5步：平台资源关联
-- ============================================================================

-- 11. 平台资源关联（将用户、角色、菜单和权限关联到默认平台）
-- 说明：使用 platform_association 表实现平台维度的权限隔离
INSERT INTO `platform_association`(platform_id, object_id, object_type, status)
VALUES 
    -- 关联用户到平台 (object_type=1)
    (1, 1, 1, 1),
    
    -- 关联角色到平台 (object_type=2)
    (1, 1, 2, 1),
    
    -- 关联菜单到平台 (object_type=3)
    (1, 1, 3, 1),   -- 仪表盘
    (1, 2, 3, 1),   -- 系统管理
    (1, 3, 3, 1),   -- 用户管理
    (1, 4, 3, 1),   -- 角色管理
    (1, 5, 3, 1),   -- 菜单管理
    (1, 6, 3, 1),   -- 权限管理
    (1, 7, 3, 1),   -- 平台管理
    (1, 8, 3, 1),   -- 账号管理
    (1, 9, 3, 1),   -- 平台资源管理
    
    -- 关联权限到平台 (object_type=4)
    -- 仪表盘权限
    (1, 1, 4, 1),
    
    -- 用户管理权限
    (1, 2, 4, 1), (1, 3, 4, 1), (1, 4, 4, 1), (1, 5, 4, 1), (1, 6, 4, 1),
    
    -- 角色管理权限
    (1, 7, 4, 1), (1, 8, 4, 1), (1, 9, 4, 1), (1, 10, 4, 1), (1, 11, 4, 1), (1, 12, 4, 1),
    
    -- 菜单管理权限
    (1, 13, 4, 1), (1, 14, 4, 1), (1, 15, 4, 1), (1, 16, 4, 1), (1, 17, 4, 1),
    
    -- 权限管理权限
    (1, 18, 4, 1), (1, 19, 4, 1), (1, 20, 4, 1), (1, 21, 4, 1), (1, 22, 4, 1),
    
    -- 平台管理权限
    (1, 23, 4, 1), (1, 24, 4, 1), (1, 25, 4, 1), (1, 26, 4, 1), (1, 27, 4, 1), (1, 28, 4, 1),
    
    -- 账号管理权限
    (1, 29, 4, 1), (1, 30, 4, 1), (1, 31, 4, 1), (1, 32, 4, 1), (1, 33, 4, 1), 
    (1, 34, 4, 1), (1, 35, 4, 1), (1, 36, 4, 1),
    
    -- 平台资源管理权限
    (1, 37, 4, 1),
    
    -- 平台资源-用户管理权限
    (1, 38, 4, 1), (1, 39, 4, 1), (1, 40, 4, 1), (1, 41, 4, 1), (1, 42, 4, 1),
    
    -- 平台资源-角色管理权限
    (1, 43, 4, 1), (1, 44, 4, 1), (1, 45, 4, 1), (1, 46, 4, 1), (1, 47, 4, 1),
    
    -- 平台资源-菜单管理权限
    (1, 48, 4, 1), (1, 49, 4, 1), (1, 50, 4, 1), (1, 51, 4, 1), (1, 52, 4, 1),
    
    -- 平台资源-权限管理权限
    (1, 53, 4, 1), (1, 54, 4, 1), (1, 55, 4, 1), (1, 56, 4, 1), (1, 57, 4, 1);

-- 11.1 平台资源关联（将游客角色关联到默认平台）
INSERT INTO `platform_association`(platform_id, object_id, object_type, status)
VALUES 
    -- 关联游客角色到平台 (object_type=2)
    (1, 2, 2, 1);

-- ============================================================================
-- 初始化完成
-- 
-- 默认登录账号: admin / admin
-- 
-- 角色说明:
-- - ADMIN (超级管理员): 拥有所有权限，用于系统管理
-- - GUEST (游客): 新注册用户默认角色，仅拥有基本浏览权限（只读）
-- 
-- 菜单结构:
-- - 仪表盘
-- - 系统管理
--   - 用户管理
--   - 角色管理
--   - 菜单管理
--   - 权限管理
--   - 平台管理
--   - 账号管理
--   - 平台资源管理 (新增)
-- 
-- 游客角色权限范围:
-- - 可访问菜单: 仪表盘、系统管理及其所有子菜单（包括平台资源管理）
-- - 可查看数据: 用户、角色、菜单、权限、平台、账号、平台资源等基本信息
-- - 不可操作: 所有创建、更新、删除操作均无权限
-- 
-- 自动角色分配:
-- - 新注册用户自动获得 GUEST 角色
-- - 可通过后台管理系统为用户分配其他角色
-- 
-- 平台资源配置说明:
-- 1. 用户授权: rel_user_platform 表控制用户可以访问哪些平台
-- 2. 资源关联: platform_association 表控制平台拥有哪些资源(用户/角色/菜单/权限)
-- 3. 权限计算: 用户最终权限 = 用户角色权限 ∩ 平台资源
-- 
-- 平台资源管理接口:
-- - GET  /platforms/{platformId}/resources/summary          获取资源统计
-- - POST /platforms/{platformId}/resources/users            关联用户
-- - POST /platforms/{platformId}/resources/users/batch      批量关联用户
-- - DELETE /platforms/{platformId}/resources/users          取消用户关联
-- - DELETE /platforms/{platformId}/resources/users/batch    批量取消用户关联
-- - GET  /platforms/{platformId}/resources/users            查询已关联用户
-- - POST /platforms/{platformId}/resources/roles            关联角色
-- - POST /platforms/{platformId}/resources/roles/batch      批量关联角色
-- - DELETE /platforms/{platformId}/resources/roles          取消角色关联
-- - DELETE /platforms/{platformId}/resources/roles/batch    批量取消角色关联
-- - GET  /platforms/{platformId}/resources/roles            查询已关联角色
-- - POST /platforms/{platformId}/resources/menus            关联菜单
-- - POST /platforms/{platformId}/resources/menus/batch      批量关联菜单
-- - DELETE /platforms/{platformId}/resources/menus          取消菜单关联
-- - DELETE /platforms/{platformId}/resources/menus/batch    批量取消菜单关联
-- - GET  /platforms/{platformId}/resources/menus            查询已关联菜单
-- - POST /platforms/{platformId}/resources/permissions      关联权限
-- - POST /platforms/{platformId}/resources/permissions/batch 批量关联权限
-- - DELETE /platforms/{platformId}/resources/permissions    取消权限关联
-- - DELETE /platforms/{platformId}/resources/permissions/batch 批量取消权限关联
-- - GET  /platforms/{platformId}/resources/permissions      查询已关联权限
-- ============================================================================

-- 游客角色配置说明:
-- 1. 菜单权限: 游客可访问所有菜单（包括平台资源管理）
-- 2. 操作权限: 仅拥有查看权限（view/query），无创建、更新、删除权限
-- 3. 平台关联: 游客角色已关联到默认平台(platform_id=1)
-- 4. 自动分配: 新用户注册时自动获得游客角色(role_id=2)

