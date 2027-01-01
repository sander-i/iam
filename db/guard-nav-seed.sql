-- ============================================================================
-- GUARD 平台导航种子（菜单与权限由 AM 统一管控）
-- 平台：GUARD（platform_id = 2111672312148885506）
-- 幂等：菜单按 (platform_id, code) 判重；授权按 (platform_id, role_id, resource_id) 判重
-- 说明：
--   1. Guard 早期由 AM「平台资源同步」复制过来的控制台资源（dashboard/idm/auth/audit/plat）
--      与 Guard 实际路由无关，先软删，避免菜单树混入控制台菜单。
--   2. Guard 业务菜单以本脚本为准，权限码沿用 Guard 原有 permissionChar。
-- ============================================================================

USE iam;

SET @guard_platform_id := 2111672312148885506;

-- 1. 清理从 IAM 控制台同步过来的资源（仅 GUARD 平台，软删）
UPDATE iam_resource
SET delete_time = NOW()
WHERE platform_id = @guard_platform_id
  AND delete_time IS NULL
  AND (
    code IN ('dashboard', 'idm', 'auth', 'res', 'audit', 'plat')
    OR code LIKE 'dashboard:%'
    OR code LIKE 'idm:%'
    OR code LIKE 'auth:%'
    OR code LIKE 'res:%'
    OR code LIKE 'audit:%'
    OR code LIKE 'plat:%'
  )
  AND code NOT IN (
    'dashboard:view', 'account:view', 'platform:view', 'realname:view',
    'permission:view', 'businesslog:view', 'requestlog:view', 'systemlog:view'
  );

-- 2. Guard 业务菜单（扁平一级菜单，type=2）
INSERT INTO iam_resource (platform_id, parent_id, name, type, code, path, icon, sort, visible, status)
SELECT @guard_platform_id, 0, 'Dashboard', 2, 'dashboard:view', '/dashboard', 'Odometer', 10, 1, 1
WHERE NOT EXISTS (
  SELECT 1 FROM iam_resource
  WHERE platform_id = @guard_platform_id AND code = 'dashboard:view' AND delete_time IS NULL
);

INSERT INTO iam_resource (platform_id, parent_id, name, type, code, path, icon, sort, visible, status)
SELECT @guard_platform_id, 0, '账号管理', 2, 'account:view', '/account', 'UserFilled', 20, 1, 1
WHERE NOT EXISTS (
  SELECT 1 FROM iam_resource
  WHERE platform_id = @guard_platform_id AND code = 'account:view' AND delete_time IS NULL
);

INSERT INTO iam_resource (platform_id, parent_id, name, type, code, path, icon, sort, visible, status)
SELECT @guard_platform_id, 0, '平台管理', 2, 'platform:view', '/platform', 'Platform', 30, 1, 1
WHERE NOT EXISTS (
  SELECT 1 FROM iam_resource
  WHERE platform_id = @guard_platform_id AND code = 'platform:view' AND delete_time IS NULL
);

INSERT INTO iam_resource (platform_id, parent_id, name, type, code, path, icon, sort, visible, status)
SELECT @guard_platform_id, 0, '实名认证', 2, 'realname:view', '/realname', 'Postcard', 40, 1, 1
WHERE NOT EXISTS (
  SELECT 1 FROM iam_resource
  WHERE platform_id = @guard_platform_id AND code = 'realname:view' AND delete_time IS NULL
);

INSERT INTO iam_resource (platform_id, parent_id, name, type, code, path, icon, sort, visible, status)
SELECT @guard_platform_id, 0, '权限管理', 2, 'permission:view', '/permission', 'Key', 50, 1, 1
WHERE NOT EXISTS (
  SELECT 1 FROM iam_resource
  WHERE platform_id = @guard_platform_id AND code = 'permission:view' AND delete_time IS NULL
);

INSERT INTO iam_resource (platform_id, parent_id, name, type, code, path, icon, sort, visible, status)
SELECT @guard_platform_id, 0, '业务日志', 2, 'businesslog:view', '/businesslog', 'Document', 60, 1, 1
WHERE NOT EXISTS (
  SELECT 1 FROM iam_resource
  WHERE platform_id = @guard_platform_id AND code = 'businesslog:view' AND delete_time IS NULL
);

INSERT INTO iam_resource (platform_id, parent_id, name, type, code, path, icon, sort, visible, status)
SELECT @guard_platform_id, 0, '请求日志', 2, 'requestlog:view', '/requestlog', 'Tickets', 70, 1, 1
WHERE NOT EXISTS (
  SELECT 1 FROM iam_resource
  WHERE platform_id = @guard_platform_id AND code = 'requestlog:view' AND delete_time IS NULL
);

INSERT INTO iam_resource (platform_id, parent_id, name, type, code, path, icon, sort, visible, status)
SELECT @guard_platform_id, 0, '系统日志', 2, 'systemlog:view', '/systemlog', 'Notebook', 80, 1, 1
WHERE NOT EXISTS (
  SELECT 1 FROM iam_resource
  WHERE platform_id = @guard_platform_id AND code = 'systemlog:view' AND delete_time IS NULL
);

-- 3. 默认成员授权：除请求日志/系统日志（管理员专属）外的业务菜单
INSERT INTO iam_role_resource (platform_id, role_id, resource_id)
SELECT @guard_platform_id, r.id, res.id
FROM iam_role r
JOIN iam_resource res
  ON res.platform_id = @guard_platform_id
 AND res.delete_time IS NULL
 AND res.code IN (
   'dashboard:view', 'account:view', 'platform:view',
   'realname:view', 'permission:view', 'businesslog:view'
 )
WHERE r.platform_id = @guard_platform_id
  AND r.code = 'DEFAULT_MEMBER'
  AND r.delete_time IS NULL
  AND NOT EXISTS (
    SELECT 1 FROM iam_role_resource rr
    WHERE rr.platform_id = @guard_platform_id
      AND rr.role_id = r.id
      AND rr.resource_id = res.id
      AND rr.delete_time IS NULL
  );
-- ============================================================================
-- 4. 请求日志管理权限（原文查看 / 跨用户排查 / 重放）
--    菜单权限 requestlog:view 只允许看自己的脱敏日志；
--    requestlog:manage 才允许跨用户、看原文、建副本、重放。
--    已有的 requestlog:view 授权角色自动补授 manage，避免升级后管理员无法排查。
-- ============================================================================
INSERT INTO iam_resource (platform_id, parent_id, name, type, code, path, icon, sort, visible, status)
SELECT @guard_platform_id, COALESCE(v.id, 0), '请求日志管理', 3, 'requestlog:manage', NULL, NULL, 0, 0, 1
FROM (SELECT 1) dummy
LEFT JOIN iam_resource v
  ON v.platform_id = @guard_platform_id
 AND v.code = 'requestlog:view'
 AND v.delete_time IS NULL
WHERE NOT EXISTS (
  SELECT 1 FROM iam_resource
  WHERE platform_id = @guard_platform_id AND code = 'requestlog:manage' AND delete_time IS NULL
);

INSERT INTO iam_role_resource (platform_id, role_id, resource_id)
SELECT DISTINCT @guard_platform_id, rr.role_id, m.id
FROM iam_role_resource rr
JOIN iam_resource v
  ON v.id = rr.resource_id
 AND v.platform_id = @guard_platform_id
 AND v.code = 'requestlog:view'
 AND v.delete_time IS NULL
JOIN iam_resource m
  ON m.platform_id = @guard_platform_id
 AND m.code = 'requestlog:manage'
 AND m.delete_time IS NULL
WHERE rr.platform_id = @guard_platform_id
  AND rr.delete_time IS NULL
  AND NOT EXISTS (
    SELECT 1 FROM iam_role_resource x
    WHERE x.platform_id = @guard_platform_id
      AND x.role_id = rr.role_id
      AND x.resource_id = m.id
      AND x.delete_time IS NULL
  );

-- ============================================================================
-- 5. 系统日志管理权限（原文查看 / 清理）
--    菜单权限 systemlog:view 只能看脱敏日志；
--    systemlog:manage 才允许读取原文与执行清理。
-- ============================================================================
INSERT INTO iam_resource (platform_id, parent_id, name, type, code, path, icon, sort, visible, status)
SELECT @guard_platform_id, COALESCE(v.id, 0), '系统日志管理', 3, 'systemlog:manage', NULL, NULL, 0, 0, 1
FROM (SELECT 1) dummy
LEFT JOIN iam_resource v
  ON v.platform_id = @guard_platform_id
 AND v.code = 'systemlog:view'
 AND v.delete_time IS NULL
WHERE NOT EXISTS (
  SELECT 1 FROM iam_resource
  WHERE platform_id = @guard_platform_id AND code = 'systemlog:manage' AND delete_time IS NULL
);

INSERT INTO iam_role_resource (platform_id, role_id, resource_id)
SELECT DISTINCT @guard_platform_id, rr.role_id, m.id
FROM iam_role_resource rr
JOIN iam_resource v
  ON v.id = rr.resource_id
 AND v.platform_id = @guard_platform_id
 AND v.code = 'systemlog:view'
 AND v.delete_time IS NULL
JOIN iam_resource m
  ON m.platform_id = @guard_platform_id
 AND m.code = 'systemlog:manage'
 AND m.delete_time IS NULL
WHERE rr.platform_id = @guard_platform_id
  AND rr.delete_time IS NULL
  AND NOT EXISTS (
    SELECT 1 FROM iam_role_resource x
    WHERE x.platform_id = @guard_platform_id
      AND x.role_id = rr.role_id
      AND x.resource_id = m.id
      AND x.delete_time IS NULL
  );
