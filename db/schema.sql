-- ============================================================================
-- IAM 控制台数据库 Schema（重构后）
-- 依据：docs/iam-refactor.md v1.1
-- 数据域：iam_（核心域）/ auth_（认证运行时）/ stat_（统计分析）
-- 适用范围：无历史数据的开发阶段，直接重建；上线后变更需迁移脚本+灰度。
-- ============================================================================

-- 目标库：IAM 控制台主库；stat_* 初期与主库同库（见方案 §9.1 分析库说明）
USE iam;

-- ============================================================================
-- 删除旧表（旧 RuoYi 系多平台模型，本次整体重写）
-- ============================================================================
DROP TABLE IF EXISTS `query_condition`;
DROP TABLE IF EXISTS `config_field`;
DROP TABLE IF EXISTS `role_permission`;
DROP TABLE IF EXISTS `role_menu`;
DROP TABLE IF EXISTS `platform_association`;
DROP TABLE IF EXISTS `sys_code_item`;
DROP TABLE IF EXISTS `rel_user_role`;
DROP TABLE IF EXISTS `rel_user_platform`;
DROP TABLE IF EXISTS `rel_user_community_account`;
DROP TABLE IF EXISTS `rel_user_community`;
DROP TABLE IF EXISTS `social_binding`;
DROP TABLE IF EXISTS `rel_platform_code`;
DROP TABLE IF EXISTS `user`;
DROP TABLE IF EXISTS `permission`;
DROP TABLE IF EXISTS `audit_log`;
DROP TABLE IF EXISTS `config_table`;
DROP TABLE IF EXISTS `sys_code_type`;
DROP TABLE IF EXISTS `request_log`;
DROP TABLE IF EXISTS `role`;
DROP TABLE IF EXISTS `platform`;
DROP TABLE IF EXISTS `menu`;
DROP TABLE IF EXISTS `community`;
DROP TABLE IF EXISTS `business_log`;
DROP TABLE IF EXISTS `account`;
-- 方案 §9.9 提到删除 iam_login_log（当前库无此表，此处仅防御性清理）
DROP TABLE IF EXISTS `iam_login_log`;

-- ============================================================================
-- 一、全局表（无 platform_id）
-- ============================================================================

-- 1. 平台表（租户上下文）
CREATE TABLE `iam_platform` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(64) NOT NULL COMMENT '平台名称',
  `code` VARCHAR(32) NOT NULL COMMENT '平台编码',
  `type` TINYINT NOT NULL DEFAULT 1 COMMENT '1=内置(控制台自身) 2=被管平台',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1=启用 0=停用',
  `sync_mode` TINYINT NOT NULL DEFAULT 1 COMMENT '资源同步 1=手动 2=定时 3=事件推送',
  `remark` VARCHAR(255) DEFAULT NULL,
  `create_by` BIGINT DEFAULT NULL,
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_time` DATETIME NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_code` (`code`, `delete_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='平台(租户上下文)表';

-- 2. 全局用户表（自然人；user_no 全局唯一，软删用 deleted=1 且不进唯一键）
CREATE TABLE `iam_user` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_no` VARCHAR(32) NOT NULL COMMENT '全局用户编号/工号',
  `real_name` VARCHAR(64) NOT NULL COMMENT '姓名',
  `mobile` VARCHAR(20) DEFAULT NULL,
  `email` VARCHAR(128) DEFAULT NULL,
  `avatar` VARCHAR(255) DEFAULT NULL,
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1=启用 0=禁用',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '软删标记;user_no 为全局唯一工号,禁止复用,故软删不参与唯一键',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_no` (`user_no`),
  KEY `idx_mobile` (`mobile`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='全局用户表(自然人)';

-- ============================================================================
-- 二、平台内表（带 platform_id）
-- ============================================================================

-- 3. 账号表（平台内登录凭证）
CREATE TABLE `iam_account` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL COMMENT 'iam_user.id',
  `platform_id` BIGINT NOT NULL COMMENT 'iam_platform.id',
  `account_name` VARCHAR(64) NOT NULL COMMENT '该平台内登录名',
  `password` VARCHAR(128) DEFAULT NULL COMMENT 'BCrypt密文;NULL 表示仅 SSO 登录',
  `status` TINYINT NOT NULL DEFAULT 1,
  `last_login_time` DATETIME DEFAULT NULL,
  `last_login_ip` VARCHAR(64) DEFAULT NULL,
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_time` DATETIME NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_platform_account` (`platform_id`,`account_name`,`delete_time`),
  KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='账号表(平台内登录凭证)';

-- 4. 平台-用户关系表
CREATE TABLE `iam_platform_user` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `platform_id` BIGINT NOT NULL,
  `user_id` BIGINT NOT NULL,
  `org_id` BIGINT DEFAULT NULL COMMENT '所属组织(iam_org.id),用于 data_scope=3(本组织及以下)',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1=正常 0=该平台内禁用',
  `empower` TINYINT NOT NULL DEFAULT 0 COMMENT 'OAuth同意 0=未授权 1=已授权',
  `create_by` BIGINT DEFAULT NULL,
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_time` DATETIME NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_platform_user` (`platform_id`,`user_id`,`delete_time`),
  KEY `idx_user` (`user_id`),
  KEY `idx_org` (`org_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='平台-用户关系表';

-- 5. 角色表（平台内，不可跨平台）
CREATE TABLE `iam_role` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `platform_id` BIGINT NOT NULL COMMENT '所属平台,角色不可跨平台',
  `name` VARCHAR(64) NOT NULL,
  `code` VARCHAR(64) NOT NULL COMMENT '角色编码,平台内唯一',
  `data_scope` TINYINT NOT NULL DEFAULT 4 COMMENT '默认最小权限,防止误配;1=全部 2=本平台 3=本组织及以下 4=本人 5=自定义',
  `is_default` TINYINT NOT NULL DEFAULT 0 COMMENT '该平台默认角色,注册/加入平台时分配',
  `status` TINYINT NOT NULL DEFAULT 1,
  `remark` VARCHAR(255) DEFAULT NULL,
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_time` DATETIME NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_platform_code` (`platform_id`,`code`,`delete_time`),
  KEY `idx_platform` (`platform_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色表(平台内)';

-- 6. 资源表（菜单/按钮/API/数据权限）
CREATE TABLE `iam_resource` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `platform_id` BIGINT NOT NULL COMMENT '所属平台',
  `parent_id` BIGINT NOT NULL DEFAULT 0 COMMENT '父资源id,0为根',
  `name` VARCHAR(64) NOT NULL,
  `type` TINYINT NOT NULL COMMENT '1=目录 2=菜单 3=按钮 4=API 5=数据权限',
  `code` VARCHAR(128) NOT NULL COMMENT '资源标识/权限点,如 idm:user:list;一旦创建不可修改,如需变更,新增资源并迁移授权',
  `path` VARCHAR(255) DEFAULT NULL COMMENT '前端路由',
  `component` VARCHAR(255) DEFAULT NULL COMMENT '前端组件',
  `api_method` VARCHAR(8) DEFAULT NULL COMMENT 'type=4: GET/POST/PUT/DELETE',
  `api_path` VARCHAR(255) DEFAULT NULL COMMENT 'type=4: 接口路径/正则',
  `icon` VARCHAR(64) DEFAULT NULL,
  `sort` INT NOT NULL DEFAULT 0,
  `visible` TINYINT NOT NULL DEFAULT 1,
  `status` TINYINT NOT NULL DEFAULT 1,
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_time` DATETIME NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_platform_code` (`platform_id`,`code`,`delete_time`),
  KEY `idx_platform_parent` (`platform_id`,`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='资源表(菜单/按钮/API/数据权限)';

-- 7. 用户-角色关联表
CREATE TABLE `iam_user_role` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `platform_id` BIGINT NOT NULL COMMENT '冗余,与role.platform_id一致',
  `user_id` BIGINT NOT NULL,
  `role_id` BIGINT NOT NULL,
  `create_by` BIGINT DEFAULT NULL,
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_time` DATETIME NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_role` (`platform_id`,`user_id`,`role_id`,`delete_time`),
  KEY `idx_role` (`role_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户-角色关联表';

-- 8. 角色-资源关联表
CREATE TABLE `iam_role_resource` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `platform_id` BIGINT NOT NULL COMMENT '冗余,与role.platform_id一致',
  `role_id` BIGINT NOT NULL,
  `resource_id` BIGINT NOT NULL,
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_time` DATETIME NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_resource` (`platform_id`,`role_id`,`resource_id`,`delete_time`),
  KEY `idx_resource` (`resource_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色-资源关联表';

-- ============================================================================
-- 三、补充表
-- ============================================================================

-- 9. 平台接入客户端（OAuth2，原 SSO sso_client）
CREATE TABLE `iam_platform_client` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `platform_id` BIGINT NOT NULL COMMENT '所属平台',
  `client_id` VARCHAR(64) NOT NULL COMMENT 'OAuth2 客户端ID',
  `client_secret` VARCHAR(128) DEFAULT NULL COMMENT '机密客户端密钥(SHA-256哈希存储),公共客户端为空;不可回显,仅创建/重置时返回一次明文;客户端认证频率高,BCrypt不适用',
  `name` VARCHAR(128) NOT NULL COMMENT '客户端名称',
  `client_type` VARCHAR(16) NOT NULL COMMENT 'web-bff/web-spa/android/ios/macos',
  `redirect_uris` JSON NOT NULL COMMENT '授权回调白名单',
  `post_logout_redirect_uris` JSON DEFAULT NULL COMMENT '登出回跳白名单',
  `logout_callback_url` VARCHAR(512) DEFAULT NULL COMMENT '登出异步通知地址',
  `scope` JSON DEFAULT NULL COMMENT '授权范围',
  `login_customization` JSON DEFAULT NULL COMMENT '登录页定制化(样式+功能)',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1=启用 0=停用',
  `remark` VARCHAR(512) DEFAULT NULL,
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_time` DATETIME NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_client_id` (`client_id`, `delete_time`),
  KEY `idx_platform` (`platform_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='平台接入客户端(OAuth2,原 SSO sso_client)';

-- 10. 组织表（平台内）
CREATE TABLE `iam_org` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `platform_id` BIGINT NOT NULL,
  `parent_id` BIGINT NOT NULL DEFAULT 0,
  `name` VARCHAR(64) NOT NULL,
  `sort` INT NOT NULL DEFAULT 0,
  `status` TINYINT NOT NULL DEFAULT 1,
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_time` DATETIME NULL,
  PRIMARY KEY (`id`),
  KEY `idx_platform_parent` (`platform_id`,`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='组织表(平台内)';

-- 11. 角色-自定义组织数据范围
CREATE TABLE `iam_role_org` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `platform_id` BIGINT NOT NULL,
  `role_id` BIGINT NOT NULL,
  `org_id` BIGINT NOT NULL,
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `delete_time` DATETIME NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_org` (`platform_id`,`role_id`,`org_id`,`delete_time`),
  KEY `idx_org` (`org_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色-自定义组织数据范围';

-- 12. 操作日志（§11 按月分区，分区键 oper_time）
CREATE TABLE `iam_oper_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `platform_id` BIGINT NOT NULL,
  `user_id` BIGINT DEFAULT NULL,
  `module` VARCHAR(64) DEFAULT NULL,
  `action` VARCHAR(128) DEFAULT NULL,
  `method` VARCHAR(8) DEFAULT NULL,
  `path` VARCHAR(255) DEFAULT NULL,
  `params` TEXT,
  `result` TINYINT NOT NULL DEFAULT 1,
  `cost_ms` BIGINT DEFAULT NULL,
  `ip` VARCHAR(64) DEFAULT NULL,
  `oper_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`, `oper_time`),
  KEY `idx_platform_time` (`platform_id`,`oper_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志';

-- 13. 授权变更日志（§11 按月分区，分区键 create_time）
CREATE TABLE `iam_auth_change_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `platform_id` BIGINT NOT NULL,
  `operator_id` BIGINT DEFAULT NULL,
  `target_type` VARCHAR(32) NOT NULL COMMENT 'user/role/resource',
  `target_id` BIGINT NOT NULL,
  `change_type` VARCHAR(16) NOT NULL COMMENT 'grant/revoke',
  `before_json` JSON NULL,
  `after_json` JSON NULL,
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`, `create_time`),
  KEY `idx_platform_time` (`platform_id`,`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='授权变更日志';

-- ============================================================================
-- 四、认证运行时域（auth_）与统计分析域（stat_）
-- ============================================================================

-- 14. 认证会话表（持久化会话，用于会话时长结算与审计）
CREATE TABLE `auth_session` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `platform_id` BIGINT NOT NULL COMMENT '所属平台',
  `user_id` BIGINT NOT NULL COMMENT 'iam_user.id',
  `account_id` BIGINT NOT NULL COMMENT 'iam_account.id',
  `session_id` VARCHAR(64) NOT NULL COMMENT '会话唯一标识',
  `login_time` DATETIME NOT NULL COMMENT '登录时间',
  `last_active_time` DATETIME NOT NULL COMMENT '最后活跃时间(心跳刷新)',
  `expire_time` DATETIME NOT NULL COMMENT '过期时间(空闲超时)',
  `logout_time` DATETIME DEFAULT NULL COMMENT '登出/失效时间',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1=在线 0=已登出/失效',
  `duration_seconds` INT NOT NULL DEFAULT 0 COMMENT '会话时长(秒,登出时结算)',
  `logout_type` TINYINT DEFAULT NULL COMMENT '0=主动登出 1=空闲超时 2=被踢 3=会话过期',
  `ip` VARCHAR(64) DEFAULT NULL,
  `user_agent` VARCHAR(512) DEFAULT NULL,
  `device` VARCHAR(32) DEFAULT NULL COMMENT 'web/android/ios/macos',
  `platform_deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '平台已硬删标记;0=正常 1=平台已删(孤儿归档)',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_session_id` (`session_id`),
  KEY `idx_platform_login` (`platform_id`, `login_time`),
  KEY `idx_platform_active` (`platform_id`, `last_active_time`),
  KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='认证会话表';

-- 15. 认证登录日志（替代原 iam_login_log；§11 按月分区，分区键 login_time）
CREATE TABLE `auth_login_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `platform_id` BIGINT NOT NULL DEFAULT 0 COMMENT '所属平台;0=全局/跨平台事件',
  `platform_code` VARCHAR(32) DEFAULT NULL COMMENT '平台编码(冗余,便于审计展示)',
  `user_id` BIGINT DEFAULT NULL COMMENT '登录失败时可能为空',
  `account_id` BIGINT DEFAULT NULL,
  `session_id` VARCHAR(64) DEFAULT NULL COMMENT '成功后关联 auth_session',
  `login_type` TINYINT NOT NULL DEFAULT 1 COMMENT '1=密码 2=SSO 3=OAuth 4=扫码',
  `result` TINYINT NOT NULL DEFAULT 1 COMMENT '1=成功 0=失败',
  `fail_reason` VARCHAR(128) DEFAULT NULL COMMENT '失败原因码',
  `ip` VARCHAR(64) DEFAULT NULL,
  `user_agent` VARCHAR(512) DEFAULT NULL,
  `device` VARCHAR(32) DEFAULT NULL,
  `platform_deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '平台已硬删标记;0=正常 1=平台已删(孤儿归档)',
  `login_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`, `login_time`),
  KEY `idx_platform_time` (`platform_id`, `login_time`),
  KEY `idx_platform_result` (`platform_id`, `result`, `login_time`),
  KEY `idx_user` (`user_id`),
  KEY `idx_account` (`account_id`, `login_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='认证登录日志';

-- 16. 平台日聚合表（Dashboard 只查此表，幂等 upsert）
CREATE TABLE `stat_platform_daily` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `platform_id` BIGINT NOT NULL COMMENT '所属平台',
  `stat_date` DATE NOT NULL COMMENT '统计日',
  `active_users` INT NOT NULL DEFAULT 0 COMMENT '日活跃用户数(去重)',
  `new_users` INT NOT NULL DEFAULT 0 COMMENT '新增用户数(当日加入平台)',
  `login_count` INT NOT NULL DEFAULT 0 COMMENT '登录次数',
  `login_fail_count` INT NOT NULL DEFAULT 0 COMMENT '登录失败次数',
  `login_fail_rate` DECIMAL(5,2) NOT NULL DEFAULT 0.00 COMMENT '登录失败率(%)',
  `online_peak` INT NOT NULL DEFAULT 0 COMMENT '在线峰值',
  `online_avg` DECIMAL(8,2) NOT NULL DEFAULT 0.00 COMMENT '在线均值',
  `session_count` INT NOT NULL DEFAULT 0 COMMENT '会话总数',
  `avg_session_seconds` DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '平均会话时长(秒)',
  `total_session_seconds` BIGINT NOT NULL DEFAULT 0 COMMENT '会话总时长(秒)',
  `platform_deleted` TINYINT NOT NULL DEFAULT 0 COMMENT '平台已硬删标记;0=正常 1=平台已删(孤儿归档)',
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_platform_date` (`platform_id`, `stat_date`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='平台运营日聚合表';

-- 17. 事件消费去重表（统计基础设施域，无 platform_id；全局表）
CREATE TABLE `stat_event_dedup` (
  `event_id` VARCHAR(64) NOT NULL,
  `consumer_group` VARCHAR(64) NOT NULL,
  `processed_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`event_id`, `consumer_group`),
  KEY `idx_processed` (`processed_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='事件消费去重表';

-- ============================================================================
-- 说明：
-- 1. 软删语义：主表/关联表统一 delete_time DATETIME NULL；软删=写 delete_time=now()；
--    查询用 delete_time IS NULL；uk 含 delete_time。例外：iam_user 用 deleted=1 且不进唯一键。
-- 2. 不建物理外键；iam_user_role.role_id 必须与 platform_id 同平台、用户须先有
--    iam_platform_user 记录，这两条在 Service 层校验。
-- 3. §11 按月分区：iam_oper_log / iam_auth_change_log / auth_login_log 三表主键已为
--    复合 (id, 时间列)，满足「分区键须为主键一部分」。按月分区与到期 DROP PARTITION
--    在部署阶段以 ALTER ... PARTITION BY RANGE 落地（避免硬编码历史月份）。
-- ============================================================================
