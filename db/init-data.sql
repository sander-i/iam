-- ============================================================================
-- IAM 控制台种子数据（重构后）
-- 依据：docs/iam-refactor.md v1.1 + docs/iam-refactor-analysis.md §3 权限码全集
-- 幂等：INSERT ... ON DUPLICATE KEY UPDATE
-- 说明：iam_account.password 为 BCrypt 密文；下方为占位，需由引导器以
--       passwordEncoder.encode(默认密码) 生成真实密文后替换（见文末注释）。
-- ============================================================================

USE iam;

-- 1. 控制台自身平台（id=1，code=IAM_CONSOLE，type=1 内置）
INSERT INTO iam_platform (id, name, code, type, status, sync_mode, remark) VALUES
  (1, 'IAM 控制台', 'IAM_CONSOLE', 1, 1, 1, 'IAM 控制台自身平台(内置)')
ON DUPLICATE KEY UPDATE name=VALUES(name), status=VALUES(status), sync_mode=VALUES(sync_mode);

-- 2. 超级管理员（全局用户，user_no 全局唯一）
INSERT INTO iam_user (id, user_no, real_name, mobile, email, status, deleted) VALUES
  (1, 'admin', '超级管理员', NULL, NULL, 1, 0)
ON DUPLICATE KEY UPDATE real_name=VALUES(real_name), status=VALUES(status);

-- 3. 超级管理员账号（IAM_CONSOLE 平台内登录凭证）
--    默认登录名 admin；password 为占位符，首次部署必须替换为自行生成的 BCrypt 密文，
--    生成方式见文末【默认口令】说明。占位符不会匹配任何口令，属失败关闭。
INSERT INTO iam_account (id, user_id, platform_id, account_name, password, status) VALUES
  (1, 1, 1, 'admin', '$2a$10$REPLACE_WITH_YOUR_OWN_BCRYPT_HASH', 1)
ON DUPLICATE KEY UPDATE status=VALUES(status);

-- 4. 超级管理员加入 IAM_CONSOLE（empower=1 已授权）
INSERT INTO iam_platform_user (id, platform_id, user_id, org_id, status, empower, create_by) VALUES
  (1, 1, 1, NULL, 1, 1, 1)
ON DUPLICATE KEY UPDATE status=VALUES(status), empower=VALUES(empower);

-- 5. 角色：SUPER_ADMIN(超管) / DEFAULT_MEMBER(默认成员,最小权限)
INSERT INTO iam_role (id, platform_id, name, code, data_scope, is_default, status) VALUES
  (1, 1, '超级管理员', 'SUPER_ADMIN', 1, 0, 1),
  (2, 1, '默认成员', 'DEFAULT_MEMBER', 4, 1, 1)
ON DUPLICATE KEY UPDATE name=VALUES(name), data_scope=VALUES(data_scope), is_default=VALUES(is_default);

-- 6. 完整资源树（目录/菜单/按钮/API/数据权限；权限码全集见分析文档 §3）
INSERT INTO iam_resource (id, platform_id, parent_id, name, type, code, path, component, api_method, api_path, icon, sort, visible, status) VALUES
(1, 1, 0, '仪表盘', 1, 'dashboard', '/dashboard', NULL, NULL, NULL, 'Odometer',10, 1, 1),
(2, 1, 0, '平台运营', 1, 'plat', '/plat', NULL, NULL, NULL, 'Platform',20, 1, 1),
(3, 1, 0, '统一身份', 1, 'idm', '/idm', NULL, NULL, NULL, 'UserFilled',30, 1, 1),
(4, 1, 0, '统一权限', 1, 'auth', '/auth', NULL, NULL, NULL, 'Lock',40, 1, 1),
(5, 1, 0, '审计中心', 1, 'audit', '/audit', NULL, NULL, NULL, 'Document',50, 1, 1),
(101, 1, 1, '平台概览', 2, 'dashboard:overview', '/dashboard/overview', NULL, NULL, NULL, 'DataBoard',10, 1, 1),
(102, 1, 1, '在线用户', 2, 'dashboard:online', '/dashboard/online', NULL, NULL, NULL, 'Connection',20, 1, 1),
(103, 1, 1, '登录趋势', 2, 'dashboard:login-trend', '/dashboard/login-trend', NULL, NULL, NULL, 'TrendCharts',30, 1, 1),
(104, 1, 1, '用户增长', 2, 'dashboard:user-growth', '/dashboard/user-growth', NULL, NULL, NULL, 'Histogram',40, 1, 1),
(105, 1, 1, '会话时长', 2, 'dashboard:session-duration', '/dashboard/session-duration', NULL, NULL, NULL, 'Timer',50, 1, 1),
(201, 1, 2, '平台列表', 2, 'plat:platform:list', '/system/platform', NULL, NULL, NULL, 'Files',10, 1, 1),
(202, 1, 2, '平台接入', 2, 'plat:client:list', '/platform/access', NULL, NULL, NULL, 'Link',20, 1, 1),
(203, 1, 2, '平台资源同步', 2, 'plat:resource:sync', '/system/platform-resource', NULL, NULL, NULL, 'Refresh',30, 1, 1),
(301, 1, 3, '用户管理', 2, 'idm:user:list', '/system/user', NULL, NULL, NULL, 'User',10, 1, 1),
(302, 1, 3, '账号管理', 2, 'idm:account:list', '/system/account', NULL, NULL, NULL, 'Postcard',20, 1, 1),
(303, 1, 3, '组织管理', 2, 'idm:org:list', '/system/org', NULL, NULL, NULL, 'OfficeBuilding',30, 1, 1),
(401, 1, 4, '角色管理', 2, 'auth:role:list', '/system/role', NULL, NULL, NULL, 'Avatar',10, 1, 1),
(402, 1, 4, '授权管理', 2, 'auth:assign:view', '/system/authorize', NULL, NULL, NULL, 'Key',20, 1, 1),
(403, 1, 4, '资源管理', 2, 'res:resource:list', '/system/permission', NULL, NULL, NULL, 'Grid',30, 1, 1),
(404, 1, 4, '菜单管理', 2, 'res:menu:list', '/system/menu', NULL, NULL, NULL, 'Menu',40, 1, 1),
(405, 1, 403, '按钮权限', 2, 'res:button:list', '/system/button', NULL, NULL, NULL, 'SwitchButton',50, 1, 1),
(406, 1, 403, 'API权限', 2, 'res:api:list', '/system/api', NULL, NULL, NULL, 'Cpu',60, 1, 1),
(407, 1, 403, '数据权限', 2, 'res:data:list', '/system/data', NULL, NULL, NULL, 'Coin',70, 1, 1),
(501, 1, 5, '登录日志', 2, 'audit:login:list', '/audit/login', NULL, NULL, NULL, 'Tickets',10, 1, 1),
(502, 1, 5, '操作日志', 2, 'audit:oper:list', '/audit/oper', NULL, NULL, NULL, 'EditPen',20, 1, 1),
(503, 1, 5, '授权变更日志', 2, 'audit:change:list', '/audit/change', NULL, NULL, NULL, 'Bell',30, 1, 1),
(1100, 1, 201, '新增平台', 3, 'plat:platform:create', NULL, NULL, NULL, NULL, NULL,10, 1, 1),
(1101, 1, 201, '编辑/停用/启用平台', 3, 'plat:platform:update', NULL, NULL, NULL, NULL, NULL,20, 1, 1),
(1102, 1, 201, '软删/硬删平台', 3, 'plat:platform:delete', NULL, NULL, NULL, NULL, NULL,30, 1, 1),
(1110, 1, 202, '新建客户端', 3, 'plat:client:create', NULL, NULL, NULL, NULL, NULL,10, 1, 1),
(1111, 1, 202, '编辑客户端', 3, 'plat:client:update', NULL, NULL, NULL, NULL, NULL,20, 1, 1),
(1112, 1, 202, '删除客户端', 3, 'plat:client:delete', NULL, NULL, NULL, NULL, NULL,30, 1, 1),
(1113, 1, 202, '重置密钥', 3, 'plat:client:secret', NULL, NULL, NULL, NULL, NULL,40, 1, 1),
(1114, 1, 202, '登录页定制化', 3, 'plat:client:customize', NULL, NULL, NULL, NULL, NULL,50, 1, 1),
(1115, 1, 202, '接入指南', 3, 'plat:client:guide', NULL, NULL, NULL, NULL, NULL,60, 1, 1),
(1116, 1, 202, '下载接入包', 3, 'plat:client:download', NULL, NULL, NULL, NULL, NULL,70, 1, 1),
(1120, 1, 203, '触发同步', 3, 'plat:resource:sync:trigger', NULL, NULL, NULL, NULL, NULL,10, 1, 1),
(1121, 1, 203, '导出同步结果', 3, 'plat:resource:sync:export', NULL, NULL, NULL, NULL, NULL,20, 1, 1),
(1201, 1, 301, '新增用户', 3, 'idm:user:create', NULL, NULL, NULL, NULL, NULL,10, 1, 1),
(1202, 1, 301, '编辑用户', 3, 'idm:user:update', NULL, NULL, NULL, NULL, NULL,20, 1, 1),
(1203, 1, 301, '删除用户', 3, 'idm:user:delete', NULL, NULL, NULL, NULL, NULL,30, 1, 1),
(1204, 1, 301, '重置密码', 3, 'idm:user:reset-password', NULL, NULL, NULL, NULL, NULL,40, 1, 1),
(1205, 1, 301, '分配角色/平台', 3, 'idm:user:assign', NULL, NULL, NULL, NULL, NULL,50, 1, 1),
(1206, 1, 301, '启用/禁用', 3, 'idm:user:enable-disable', NULL, NULL, NULL, NULL, NULL,60, 1, 1),
(1207, 1, 301, '导出', 3, 'idm:user:export', NULL, NULL, NULL, NULL, NULL,70, 1, 1),
(1211, 1, 302, '新增账号', 3, 'idm:account:create', NULL, NULL, NULL, NULL, NULL,10, 1, 1),
(1212, 1, 302, '编辑账号', 3, 'idm:account:update', NULL, NULL, NULL, NULL, NULL,20, 1, 1),
(1213, 1, 302, '删除账号', 3, 'idm:account:delete', NULL, NULL, NULL, NULL, NULL,30, 1, 1),
(1214, 1, 302, '重置密码', 3, 'idm:account:reset-password', NULL, NULL, NULL, NULL, NULL,40, 1, 1),
(1215, 1, 302, '启用/禁用', 3, 'idm:account:enable-disable', NULL, NULL, NULL, NULL, NULL,50, 1, 1),
(1216, 1, 302, '导出', 3, 'idm:account:export', NULL, NULL, NULL, NULL, NULL,60, 1, 1),
(1221, 1, 303, '新增组织', 3, 'idm:org:create', NULL, NULL, NULL, NULL, NULL,10, 1, 1),
(1222, 1, 303, '编辑组织', 3, 'idm:org:update', NULL, NULL, NULL, NULL, NULL,20, 1, 1),
(1223, 1, 303, '删除组织', 3, 'idm:org:delete', NULL, NULL, NULL, NULL, NULL,30, 1, 1),
(1224, 1, 303, '移动组织', 3, 'idm:org:move', NULL, NULL, NULL, NULL, NULL,40, 1, 1),
(1301, 1, 401, '新增角色', 3, 'auth:role:create', NULL, NULL, NULL, NULL, NULL,10, 1, 1),
(1302, 1, 401, '编辑角色', 3, 'auth:role:update', NULL, NULL, NULL, NULL, NULL,20, 1, 1),
(1303, 1, 401, '删除角色', 3, 'auth:role:delete', NULL, NULL, NULL, NULL, NULL,30, 1, 1),
(1304, 1, 401, '分配资源', 3, 'auth:role:assign', NULL, NULL, NULL, NULL, NULL,40, 1, 1),
(1305, 1, 401, '导出', 3, 'auth:role:export', NULL, NULL, NULL, NULL, NULL,50, 1, 1),
(1311, 1, 402, '授权', 3, 'auth:assign:grant', NULL, NULL, NULL, NULL, NULL,10, 1, 1),
(1312, 1, 402, '撤销授权', 3, 'auth:assign:revoke', NULL, NULL, NULL, NULL, NULL,20, 1, 1),
(1313, 1, 402, '导出', 3, 'auth:assign:export', NULL, NULL, NULL, NULL, NULL,30, 1, 1),
(1321, 1, 403, '新增资源', 3, 'res:resource:create', NULL, NULL, NULL, NULL, NULL,10, 1, 1),
(1322, 1, 403, '编辑资源', 3, 'res:resource:update', NULL, NULL, NULL, NULL, NULL,20, 1, 1),
(1323, 1, 403, '删除资源', 3, 'res:resource:delete', NULL, NULL, NULL, NULL, NULL,30, 1, 1),
(1331, 1, 404, '新增菜单', 3, 'res:menu:create', NULL, NULL, NULL, NULL, NULL,10, 1, 1),
(1332, 1, 404, '编辑菜单', 3, 'res:menu:update', NULL, NULL, NULL, NULL, NULL,20, 1, 1),
(1333, 1, 404, '删除菜单', 3, 'res:menu:delete', NULL, NULL, NULL, NULL, NULL,30, 1, 1),
(1341, 1, 405, '新增按钮', 3, 'res:button:create', NULL, NULL, NULL, NULL, NULL,10, 1, 1),
(1342, 1, 405, '编辑按钮', 3, 'res:button:update', NULL, NULL, NULL, NULL, NULL,20, 1, 1),
(1343, 1, 405, '删除按钮', 3, 'res:button:delete', NULL, NULL, NULL, NULL, NULL,30, 1, 1),
(1351, 1, 406, '新增API', 3, 'res:api:create', NULL, NULL, NULL, NULL, NULL,10, 1, 1),
(1352, 1, 406, '编辑API', 3, 'res:api:update', NULL, NULL, NULL, NULL, NULL,20, 1, 1),
(1353, 1, 406, '删除API', 3, 'res:api:delete', NULL, NULL, NULL, NULL, NULL,30, 1, 1),
(1361, 1, 407, '新增数据权限', 3, 'res:data:create', NULL, NULL, NULL, NULL, NULL,10, 1, 1),
(1362, 1, 407, '编辑数据权限', 3, 'res:data:update', NULL, NULL, NULL, NULL, NULL,20, 1, 1),
(1363, 1, 407, '删除数据权限', 3, 'res:data:delete', NULL, NULL, NULL, NULL, NULL,30, 1, 1),
(1401, 1, 501, '导出', 3, 'audit:login:export', NULL, NULL, NULL, NULL, NULL,10, 1, 1),
(1402, 1, 501, '查看详情', 3, 'audit:login:detail', NULL, NULL, NULL, NULL, NULL,20, 1, 1),
(1411, 1, 502, '导出', 3, 'audit:oper:export', NULL, NULL, NULL, NULL, NULL,10, 1, 1),
(1412, 1, 502, '查看详情', 3, 'audit:oper:detail', NULL, NULL, NULL, NULL, NULL,20, 1, 1),
(1421, 1, 503, '导出', 3, 'audit:change:export', NULL, NULL, NULL, NULL, NULL,10, 1, 1),
(1422, 1, 503, '查看详情', 3, 'audit:change:detail', NULL, NULL, NULL, NULL, NULL,20, 1, 1),
(2101, 1, 101, '平台概览接口', 4, 'api:dashboard:overview', NULL, NULL, 'GET', '/api/v1/dashboard/overview', NULL,10, 1, 1),
(2102, 1, 102, '在线用户接口', 4, 'api:dashboard:online', NULL, NULL, 'GET', '/api/v1/dashboard/online', NULL,20, 1, 1),
(2103, 1, 103, '登录趋势接口', 4, 'api:dashboard:login-trend', NULL, NULL, 'GET', '/api/v1/dashboard/login-trend', NULL,30, 1, 1),
(2104, 1, 104, '用户增长接口', 4, 'api:dashboard:user-growth', NULL, NULL, 'GET', '/api/v1/dashboard/user-growth', NULL,40, 1, 1),
(2105, 1, 105, '会话时长接口', 4, 'api:dashboard:session-duration', NULL, NULL, 'GET', '/api/v1/dashboard/session-duration', NULL,50, 1, 1),
(2201, 1, 201, '平台查询接口', 4, 'api:plat:platform:query', NULL, NULL, 'GET', '/api/v1/platforms', NULL,10, 1, 1),
(2202, 1, 201, '平台更新接口', 4, 'api:plat:platform:update', NULL, NULL, 'PUT', '/api/v1/platforms/{id}', NULL,20, 1, 1),
(2203, 1, 201, '平台删除接口', 4, 'api:plat:platform:delete', NULL, NULL, 'DELETE', '/api/v1/platforms/{id}', NULL,30, 1, 1),
(2204, 1, 201, '平台创建接口', 4, 'api:plat:platform:create', NULL, NULL, 'POST', '/api/v1/platforms', NULL,40, 1, 1),
(2211, 1, 202, '客户端查询接口', 4, 'api:plat:client:query', NULL, NULL, 'GET', '/api/v1/platform/clients', NULL,10, 1, 1),
(2212, 1, 202, '客户端创建接口', 4, 'api:plat:client:create', NULL, NULL, 'POST', '/api/v1/platform/clients', NULL,20, 1, 1),
(2213, 1, 202, '客户端更新接口', 4, 'api:plat:client:update', NULL, NULL, 'PUT', '/api/v1/platform/clients/{clientId}', NULL,30, 1, 1),
(2214, 1, 202, '客户端删除接口', 4, 'api:plat:client:delete', NULL, NULL, 'DELETE', '/api/v1/platform/clients/{clientId}', NULL,40, 1, 1),
(2215, 1, 202, '重置密钥接口', 4, 'api:plat:client:secret', NULL, NULL, 'POST', '/api/v1/platform/clients/{clientId}/secret', NULL,50, 1, 1),
(2221, 1, 203, '资源同步接口', 4, 'api:plat:resource:sync', NULL, NULL, 'POST', '/api/v1/platform/resource/sync', NULL,10, 1, 1),
(2301, 1, 301, '用户查询接口', 4, 'api:idm:user:query', NULL, NULL, 'GET', '/api/v1/users', NULL,10, 1, 1),
(2302, 1, 301, '用户创建接口', 4, 'api:idm:user:create', NULL, NULL, 'POST', '/api/v1/users', NULL,20, 1, 1),
(2303, 1, 301, '用户更新接口', 4, 'api:idm:user:update', NULL, NULL, 'PUT', '/api/v1/users/{id}', NULL,30, 1, 1),
(2304, 1, 301, '用户删除接口', 4, 'api:idm:user:delete', NULL, NULL, 'DELETE', '/api/v1/users/{id}', NULL,40, 1, 1),
(2305, 1, 301, '重置密码接口', 4, 'api:idm:user:reset-password', NULL, NULL, 'POST', '/api/v1/users/{id}/reset-password', NULL,50, 1, 1),
(2306, 1, 301, '分配角色/平台接口', 4, 'api:idm:user:assign', NULL, NULL, 'POST', '/api/v1/users/{id}/assign', NULL,60, 1, 1),
(2311, 1, 302, '账号查询接口', 4, 'api:idm:account:query', NULL, NULL, 'GET', '/api/v1/accounts', NULL,10, 1, 1),
(2312, 1, 302, '账号创建接口', 4, 'api:idm:account:create', NULL, NULL, 'POST', '/api/v1/accounts', NULL,20, 1, 1),
(2313, 1, 302, '账号更新接口', 4, 'api:idm:account:update', NULL, NULL, 'PUT', '/api/v1/accounts/{id}', NULL,30, 1, 1),
(2314, 1, 302, '账号删除接口', 4, 'api:idm:account:delete', NULL, NULL, 'DELETE', '/api/v1/accounts/{id}', NULL,40, 1, 1),
(2321, 1, 303, '组织查询接口', 4, 'api:idm:org:query', NULL, NULL, 'GET', '/api/v1/orgs', NULL,10, 1, 1),
(2322, 1, 303, '组织创建接口', 4, 'api:idm:org:create', NULL, NULL, 'POST', '/api/v1/orgs', NULL,20, 1, 1),
(2323, 1, 303, '组织更新接口', 4, 'api:idm:org:update', NULL, NULL, 'PUT', '/api/v1/orgs/{id}', NULL,30, 1, 1),
(2324, 1, 303, '组织删除接口', 4, 'api:idm:org:delete', NULL, NULL, 'DELETE', '/api/v1/orgs/{id}', NULL,40, 1, 1),
(2401, 1, 401, '角色查询接口', 4, 'api:auth:role:query', NULL, NULL, 'GET', '/api/v1/roles', NULL,10, 1, 1),
(2402, 1, 401, '角色创建接口', 4, 'api:auth:role:create', NULL, NULL, 'POST', '/api/v1/roles', NULL,20, 1, 1),
(2403, 1, 401, '角色更新接口', 4, 'api:auth:role:update', NULL, NULL, 'PUT', '/api/v1/roles/{id}', NULL,30, 1, 1),
(2404, 1, 401, '角色删除接口', 4, 'api:auth:role:delete', NULL, NULL, 'DELETE', '/api/v1/roles/{id}', NULL,40, 1, 1),
(2405, 1, 401, '角色分配资源接口', 4, 'api:auth:role:assign', NULL, NULL, 'POST', '/api/v1/roles/{id}/resources', NULL,50, 1, 1),
(2411, 1, 402, '授权查询接口', 4, 'api:auth:assign:query', NULL, NULL, 'GET', '/api/v1/assignments', NULL,10, 1, 1),
(2412, 1, 402, '授权接口', 4, 'api:auth:assign:grant', NULL, NULL, 'POST', '/api/v1/assignments', NULL,20, 1, 1),
(2413, 1, 402, '撤销授权接口', 4, 'api:auth:assign:revoke', NULL, NULL, 'DELETE', '/api/v1/assignments', NULL,30, 1, 1),
(2421, 1, 403, '资源查询接口', 4, 'api:res:resource:query', NULL, NULL, 'GET', '/api/v1/resources', NULL,10, 1, 1),
(2431, 1, 404, '菜单查询接口', 4, 'api:res:menu:query', NULL, NULL, 'GET', '/api/v1/resources/menus', NULL,10, 1, 1),
(2441, 1, 405, '按钮查询接口', 4, 'api:res:button:query', NULL, NULL, 'GET', '/api/v1/resources/buttons', NULL,10, 1, 1),
(2451, 1, 406, 'API查询接口', 4, 'api:res:api:query', NULL, NULL, 'GET', '/api/v1/resources/apis', NULL,10, 1, 1),
(2461, 1, 407, '数据权限查询接口', 4, 'api:res:data:query', NULL, NULL, 'GET', '/api/v1/resources/data', NULL,10, 1, 1),
(2501, 1, 501, '登录日志查询接口', 4, 'api:audit:login:query', NULL, NULL, 'GET', '/api/v1/audit/login', NULL,10, 1, 1),
(2511, 1, 502, '操作日志查询接口', 4, 'api:audit:oper:query', NULL, NULL, 'GET', '/api/v1/audit/oper', NULL,10, 1, 1),
(2521, 1, 503, '授权变更日志查询接口', 4, 'api:audit:change:query', NULL, NULL, 'GET', '/api/v1/audit/change', NULL,10, 1, 1),
(3001, 1, 407, '全部数据', 5, 'res:data:scope:all', NULL, NULL, NULL, NULL, NULL,10, 1, 1),
(3002, 1, 407, '本平台数据', 5, 'res:data:scope:platform', NULL, NULL, NULL, NULL, NULL,20, 1, 1),
(3003, 1, 407, '本组织及以下', 5, 'res:data:scope:org', NULL, NULL, NULL, NULL, NULL,30, 1, 1),
(3004, 1, 407, '本人数据', 5, 'res:data:scope:self', NULL, NULL, NULL, NULL, NULL,40, 1, 1),
(3005, 1, 407, '自定义数据', 5, 'res:data:scope:custom', NULL, NULL, NULL, NULL, NULL,50, 1, 1)
ON DUPLICATE KEY UPDATE name=VALUES(name), type=VALUES(type), parent_id=VALUES(parent_id),
  api_method=VALUES(api_method), api_path=VALUES(api_path), status=VALUES(status);

-- 7. 超级管理员授予 SUPER_ADMIN 角色
INSERT INTO iam_user_role (id, platform_id, user_id, role_id, create_by) VALUES
  (1, 1, 1, 1, 1)
ON DUPLICATE KEY UPDATE create_by=VALUES(create_by);

-- 8. SUPER_ADMIN 授予全部资源（授权全集）
INSERT INTO iam_role_resource (platform_id, role_id, resource_id) VALUES
  (1, 1, 1),
  (1, 1, 2),
  (1, 1, 3),
  (1, 1, 4),
  (1, 1, 5),
  (1, 1, 101),
  (1, 1, 102),
  (1, 1, 103),
  (1, 1, 104),
  (1, 1, 105),
  (1, 1, 201),
  (1, 1, 202),
  (1, 1, 203),
  (1, 1, 301),
  (1, 1, 302),
  (1, 1, 303),
  (1, 1, 401),
  (1, 1, 402),
  (1, 1, 403),
  (1, 1, 404),
  (1, 1, 405),
  (1, 1, 406),
  (1, 1, 407),
  (1, 1, 501),
  (1, 1, 502),
  (1, 1, 503),
  (1, 1, 1101),
  (1, 1, 1102),
  (1, 1, 1110),
  (1, 1, 1111),
  (1, 1, 1112),
  (1, 1, 1113),
  (1, 1, 1114),
  (1, 1, 1115),
  (1, 1, 1116),
  (1, 1, 1120),
  (1, 1, 1121),
  (1, 1, 1201),
  (1, 1, 1202),
  (1, 1, 1203),
  (1, 1, 1204),
  (1, 1, 1205),
  (1, 1, 1206),
  (1, 1, 1207),
  (1, 1, 1211),
  (1, 1, 1212),
  (1, 1, 1213),
  (1, 1, 1214),
  (1, 1, 1215),
  (1, 1, 1216),
  (1, 1, 1221),
  (1, 1, 1222),
  (1, 1, 1223),
  (1, 1, 1224),
  (1, 1, 1301),
  (1, 1, 1302),
  (1, 1, 1303),
  (1, 1, 1304),
  (1, 1, 1305),
  (1, 1, 1311),
  (1, 1, 1312),
  (1, 1, 1313),
  (1, 1, 1321),
  (1, 1, 1322),
  (1, 1, 1323),
  (1, 1, 1331),
  (1, 1, 1332),
  (1, 1, 1333),
  (1, 1, 1341),
  (1, 1, 1342),
  (1, 1, 1343),
  (1, 1, 1351),
  (1, 1, 1352),
  (1, 1, 1353),
  (1, 1, 1361),
  (1, 1, 1362),
  (1, 1, 1363),
  (1, 1, 1401),
  (1, 1, 1402),
  (1, 1, 1411),
  (1, 1, 1412),
  (1, 1, 1421),
  (1, 1, 1422),
  (1, 1, 2101),
  (1, 1, 2102),
  (1, 1, 2103),
  (1, 1, 2104),
  (1, 1, 2105),
  (1, 1, 2201),
  (1, 1, 2202),
  (1, 1, 2203),
  (1, 1, 2211),
  (1, 1, 2212),
  (1, 1, 2213),
  (1, 1, 2214),
  (1, 1, 2215),
  (1, 1, 2221),
  (1, 1, 2301),
  (1, 1, 2302),
  (1, 1, 2303),
  (1, 1, 2304),
  (1, 1, 2305),
  (1, 1, 2306),
  (1, 1, 2311),
  (1, 1, 2312),
  (1, 1, 2313),
  (1, 1, 2314),
  (1, 1, 2321),
  (1, 1, 2322),
  (1, 1, 2323),
  (1, 1, 2324),
  (1, 1, 2401),
  (1, 1, 2402),
  (1, 1, 2403),
  (1, 1, 2404),
  (1, 1, 2405),
  (1, 1, 2411),
  (1, 1, 2412),
  (1, 1, 2413),
  (1, 1, 2421),
  (1, 1, 2431),
  (1, 1, 2441),
  (1, 1, 2451),
  (1, 1, 2461),
  (1, 1, 2501),
  (1, 1, 2511),
  (1, 1, 2521),
  (1, 1, 3001),
  (1, 1, 3002),
  (1, 1, 3003),
  (1, 1, 3004),
  (1, 1, 3005)
ON DUPLICATE KEY UPDATE resource_id=VALUES(resource_id);

-- 9. DEFAULT_MEMBER 默认仅授予「仪表盘/平台概览」菜单与概览接口（最小权限示例）
INSERT INTO iam_role_resource (platform_id, role_id, resource_id) VALUES
  (1, 2, 1), (1, 2, 101), (1, 2, 2101)
ON DUPLICATE KEY UPDATE resource_id=VALUES(resource_id);

-- 10. 平台接入客户端（OAuth2；原 SSO 本地 clients.json 迁移至此，SSO 经内部接口拉取）
--     AM 账号管理平台（client_id 为占位，部署时替换为你在 SSO 注册得到的真实 client_id；
--     须与 SSO/AM 双侧 sso.client.client-id/secret 保持一致）
INSERT INTO iam_platform_client
  (id, platform_id, client_id, client_secret, name, client_type, redirect_uris,
   post_logout_redirect_uris, logout_callback_url, scope, login_customization, status, remark)
VALUES
  (1, 1, 'sso_REPLACE_WITH_YOUR_OWN_CLIENT_ID', 'REPLACE_WITH_YOUR_OWN_CLIENT_SECRET', 'AM 账号管理平台', 'web-bff',
   '["http://example.com:8649/iam/sso/callback","http://localhost:8649/iam/sso/callback"]',
   '["http://example.com:8649/iam/sso/login?redirect=/","http://localhost:8649/iam/sso/login?redirect=/","http://example.com:8649/login","http://example.com:8688/login"]',
   'http://example.com:8649/iam/sso/logout/notify',
   '["openid","profile","offline_access"]',
   '{"features":{"allowRegister":true,"heartbeatIntervalSeconds":5},"style":{"align":"center","opacity":100}}',
   1, 'AM 账号管理平台接入')
ON DUPLICATE KEY UPDATE
  name=VALUES(name), client_type=VALUES(client_type), redirect_uris=VALUES(redirect_uris),
  post_logout_redirect_uris=VALUES(post_logout_redirect_uris), logout_callback_url=VALUES(logout_callback_url),
  scope=VALUES(scope), login_customization=VALUES(login_customization), status=VALUES(status);

-- ============================================================================
-- 【默认口令】
-- 本仓库不提供任何可用的默认口令。iam_account.password 处的
-- '$2a$10$REPLACE_WITH_YOUR_OWN_BCRYPT_HASH' 是占位符，不会匹配任何口令（失败关闭）。
--
-- 首次部署必须先自行生成 BCrypt 密文并写回该行，方式任选其一：
--   1) 用 application 内已有的 PasswordService.encode(你的口令) 生成后替换；
--   2) 用 spring-security-crypto：
--        new BCryptPasswordEncoder().encode("你的口令")
--   3) 用 htpasswd（注意前缀需为 $2a$/$2b$）：
--        htpasswd -bnBC 10 "" '你的口令' | tr -d ':\n'
--
-- 口令建议 12 位以上、含大小写字母数字与符号；首次登录后立即修改。
-- ============================================================================
