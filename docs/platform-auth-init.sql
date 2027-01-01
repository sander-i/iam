-- ============================================================================
-- 【已废弃】本文件已被 am/db/schema.sql + am/db/init-data.sql 取代（IAM 控制台重构）
-- 保留仅作历史参考，请勿再用于初始化数据库。
-- 依据：docs/iam-refactor.md v1.1 + docs/iam-refactor-analysis.md
-- ============================================================================

-- =====================================================================
-- 平台授权初始化脚本（SSO OAuth authorize 接入）
-- 目标：为 SSO 注册的 client_id 登记 AM 内的平台记录（platform.app_id）
--
-- 执行顺序：
--   1. 确认已连接 am 库（use am;）
--   2. 依次执行下方语句（全部可重复执行，幂等）
--   3. 执行文末验证 SQL 确认结果
--
-- 表结构说明（platform 表）：
--   platform 表仅有主键 id，code / app_id 均无唯一约束，
--   因此不能使用 INSERT ... ON DUPLICATE KEY UPDATE，改用：
--     - 已存在记录（code = 'am'，id = 1）：UPDATE 更新 app_id
--     - 不存在记录（code = 'guard'）：INSERT ... WHERE NOT EXISTS
--
-- 占位符：app_id 中的 sso_REPLACE_WITH_YOUR_OWN_CLIENT_ID（AM）与
--         sso_REPLACE_WITH_GUARD_WEB_CLIENT_ID（Guard）均为占位值，部署时必须替换为
--         在 SSO 注册对应接入应用后得到的真实 client_id。
-- =====================================================================

-- 1. AM 账号管理平台（已存在，id = 1，更新 app_id / 状态）
UPDATE platform
SET app_id  = 'sso_REPLACE_WITH_YOUR_OWN_CLIENT_ID',
    status  = 1,
    deleted = 0
WHERE code = 'am'
  AND deleted = 0;

-- 兜底：若 platform 中无 code = 'am' 的记录（例如全新环境），插入一条（幂等：存在则跳过）
INSERT INTO platform (code, name, type, app_id, status, memo, deleted)
SELECT 'am', '账号管理平台', 1, 'sso_REPLACE_WITH_YOUR_OWN_CLIENT_ID', 1, 'SSO 接入：AM 账号管理平台', 0
WHERE NOT EXISTS (SELECT 1 FROM platform WHERE code = 'am' AND deleted = 0);

-- 2. Guard 账号管理平台（不存在，插入；幂等：存在则跳过）
INSERT INTO platform (code, name, type, app_id, status, memo, deleted)
SELECT 'guard', 'Guard 账号管理平台', 1, 'sso_REPLACE_WITH_GUARD_WEB_CLIENT_ID', 1, 'SSO 接入：Guard 账号管理平台', 0
WHERE NOT EXISTS (SELECT 1 FROM platform WHERE code = 'guard' AND deleted = 0);

-- 可选：guard 已存在但 app_id 为空时补填（幂等）
UPDATE platform
SET app_id  = 'sso_REPLACE_WITH_GUARD_WEB_CLIENT_ID',
    status  = 1
WHERE code = 'guard'
  AND deleted = 0
  AND (app_id IS NULL OR app_id = '');

-- =====================================================================
-- 验证 SQL
-- =====================================================================
-- 预期：两条记录，app_id 分别为 sso_REPLACE_WITH_YOUR_OWN_CLIENT_ID / sso_REPLACE_WITH_GUARD_WEB_CLIENT_ID，status = 1
SELECT id, code, name, app_id, status, deleted
FROM platform
WHERE code IN ('am', 'guard');

-- 预期：各返回 1 行（确认 client_id 可反查平台）
SELECT * FROM platform WHERE app_id = 'sso_REPLACE_WITH_YOUR_OWN_CLIENT_ID' AND deleted = 0;
SELECT * FROM platform WHERE app_id = 'sso_REPLACE_WITH_GUARD_WEB_CLIENT_ID' AND deleted = 0;
