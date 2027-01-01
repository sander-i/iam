-- ============================================================================
-- 【已废弃】本文件已被 am/db/schema.sql + am/db/init-data.sql 取代（IAM 控制台重构）
-- 保留仅作历史参考，请勿再用于初始化数据库。
-- 依据：docs/iam-refactor.md v1.1 + docs/iam-refactor-analysis.md
-- ============================================================================

# CREATE DATABASE `am` CHARACTER SET utf8mb4
#   COLLATE utf8mb4_unicode_ci; /*!40100 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci */ /*!80016 DEFAULT ENCRYPTION='N' */;

USE am;

-- ============================================================================
-- 表结构设计说明：多平台授权架构
-- ============================================================================
-- 核心设计思路：
-- 1. 用户通过唯一账号登录 (user.account_id -> account)
-- 2. 用户可授权多个平台 (rel_user_platform)
-- 3. 每个平台的角色、菜单、权限独立管理 (platform_association)
-- 4. 通过 platform_association 实现平台维度的权限隔离
--
-- 典型业务流程：
-- Step 1: 用户登录
--   SELECT u.* FROM user u 
--   INNER JOIN account a ON u.account_id = a.id 
--   WHERE a.account = ? AND a.password = ?
--   → 获取 userId
--
-- Step 2: 查询用户已授权的平台列表
--   SELECT * FROM rel_user_platform 
--   WHERE user_id = ? AND empower = 1
--   → 获取 platformId 列表
--
-- Step 3: 获取用户在指定平台的角色
--   SELECT r.* FROM role r
--   INNER JOIN platform_association pa ON r.id = pa.object_id
--   WHERE pa.platform_id = ? 
--     AND pa.object_type = 2  -- 2=角色
--     AND pa.object_id IN (
--       SELECT role_id FROM rel_user_role WHERE user_id = ?
--     )
--
-- Step 4: 获取用户在指定平台的菜单
--   SELECT m.* FROM menu m
--   INNER JOIN platform_association pa ON m.id = pa.object_id
--   WHERE pa.platform_id = ? 
--     AND pa.object_type = 3  -- 3=菜单
--     AND pa.status = 1
--
-- Step 5: 获取用户在指定平台的权限
--   SELECT p.* FROM permission p
--   INNER JOIN platform_association pa ON p.id = pa.object_id
--   WHERE pa.platform_id = ? 
--     AND pa.object_type = 4  -- 4=权限
--     AND pa.status = 1
--
-- 数据隔离策略：
-- - 所有资源(角色/菜单/权限)都是全局的
-- - 通过 platform_association 标记哪些资源属于哪个平台
-- - 不同平台可以有不同的角色、菜单、权限组合
-- - 用户在不同平台拥有不同的权限集合
--
-- 表创建顺序说明（按外键依赖关系）：
-- 第1层：基础表（无外键依赖）- account, community, menu, platform, role, business_log, request_log, sys_code_type, config_table, audit_log
-- 第2层：一级依赖表 - permission (→menu), user (→account), rel_platform_code (→platform, sys_code_type)
-- 第3层：二级依赖表 - rel_user_community (→user,community), rel_user_community_account (→user,community,account), rel_user_platform (→user,platform), rel_user_role (→user,role), sys_code_item (→sys_code_type)
-- 第4层：三级依赖表 - platform_association (→platform), role_menu (→role,menu), role_permission (→role,permission), config_field (→config_table)
-- 第5层：四级依赖表 - query_condition (→config_table, config_field, query_condition)
-- ============================================================================

# CREATE USER 'am'@'%' IDENTIFIED BY '<your-db-password>';
#
# GRANT ALL PRIVILEGES ON am.* TO 'am'@'%';
# ALTER USER 'am'@'%' WITH MAX_QUERIES_PER_HOUR 0 MAX_CONNECTIONS_PER_HOUR 0 MAX_UPDATES_PER_HOUR 0;
# FLUSH PRIVILEGES;
#
# # 如果客户端不支持 caching_sha2_password (如旧版本驱动)
# ALTER USER 'am'@'%' IDENTIFIED WITH mysql_native_password BY '<your-db-password>';
# FLUSH PRIVILEGES;
#
# # 验证权限配置
# SHOW GRANTS FOR 'am'@'%';

-- ============================================================================
-- 按外键依赖逆序删除表（先删子表，后删父表）
-- ============================================================================

-- 第5层：四级依赖表
DROP TABLE IF EXISTS `query_condition`;

-- 第4层：三级依赖表
DROP TABLE IF EXISTS `config_field`;
DROP TABLE IF EXISTS `role_permission`;
DROP TABLE IF EXISTS `role_menu`;
DROP TABLE IF EXISTS `platform_association`;

-- 第3层：二级依赖表
DROP TABLE IF EXISTS `sys_code_item`;
DROP TABLE IF EXISTS `rel_user_role`;
DROP TABLE IF EXISTS `rel_user_platform`;
DROP TABLE IF EXISTS `rel_user_community_account`;
DROP TABLE IF EXISTS `rel_user_community`;
DROP TABLE IF EXISTS `social_binding`;

-- 第2层：一级依赖表
DROP TABLE IF EXISTS `rel_platform_code`;
DROP TABLE IF EXISTS `user`;
DROP TABLE IF EXISTS `permission`;

-- 第1层：基础表（无外键依赖）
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

-- ============================================================================
-- 第1层:基础表(无外键依赖)
-- ============================================================================

-- 1. 帐号表
CREATE TABLE `account` (
                           `id` bigint NOT NULL AUTO_INCREMENT,
                           `community_id` bigint DEFAULT NULL COMMENT '社区id',
                           `account` varchar(255) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '帐号',
                           `password` varchar(255) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '密码',
                           `secret` varchar(150) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '密签',
                           `status` int DEFAULT NULL COMMENT '状态',
                           `deleted` int DEFAULT '0' COMMENT '逻辑删除;0 否，1 是',
                           `creator` varchar(128) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '创建人',
                           `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                           `updater` varchar(128) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '更新人',
                           `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                           PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='帐号';

-- 2. 业务日志表
CREATE TABLE `business_log` (
                                `id` bigint NOT NULL AUTO_INCREMENT,
                                `module` varchar(255) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '模块',
                                `data` varchar(255) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '数据',
                                `change_content` varchar(2000) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '变更',
                                `bid` bigint DEFAULT NULL COMMENT '业务id',
                                `creator` bigint DEFAULT NULL COMMENT '创建人',
                                `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                                PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='业务日志';

-- 3. 社区表
CREATE TABLE `community` (
                             `id` bigint NOT NULL AUTO_INCREMENT,
                             `code` varchar(50) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '社区编码',
                             `name` varchar(100) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '社区名',
                             `memo` varchar(150) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '备注',
                             `status` int DEFAULT NULL COMMENT '社区状态',
                             `deleted` int DEFAULT '0' COMMENT '逻辑删除;0 否，1 是',
                             `creator` bigint DEFAULT NULL COMMENT '创建人',
                             `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                             `updater` bigint DEFAULT NULL COMMENT '更新人',
                             `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                             PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='社区';

-- 4. 菜单表
CREATE TABLE `menu` (
                        `id` bigint NOT NULL AUTO_INCREMENT,
                        `pid` bigint COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '上级菜单',
                        `type` int DEFAULT '0' COMMENT '菜单类型;0 目录，1 菜单，2 按钮',
                        `name` varchar(50) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '菜单名称',
                        `icon` varchar(30) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '菜单图标',
                        `path` varchar(150) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '路由路径',
                        `component` varchar(150) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '前端组件路径',
                        `sort` int DEFAULT NULL COMMENT '显示排序',
                        `status` int DEFAULT NULL COMMENT '菜单状态',
                        `is_cache` int DEFAULT '0' COMMENT '是否缓存;0 否，1 是',
                        `is_visible` int DEFAULT '1' COMMENT '是否显示;0 否，1 是',
                        `memo` varchar(150) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '描述',
                        `deleted` int DEFAULT '0' COMMENT '逻辑删除;0 否，1 是',
                        `creator` bigint DEFAULT NULL COMMENT '创建人',
                        `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                        `updater` bigint DEFAULT NULL COMMENT '更新人',
                        `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                        PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='菜单';

-- 5. 平台表
CREATE TABLE `platform` (
                            `id` bigint NOT NULL AUTO_INCREMENT,
                            `code` varchar(50) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '平台编码',
                            `name` varchar(100) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '平台名',
                            `type` int DEFAULT NULL COMMENT '平台类型',
                            `app_id` varchar(255) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '平台id;随机生成id',
                            `app_secret` varchar(255) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '平台密签;md5 处理 app_id 转 base64',
                            `status` int DEFAULT NULL COMMENT '平台状态',
                            `memo` varchar(150) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '备注',
                            `deleted` int DEFAULT '0' COMMENT '逻辑删除;0 否，1 是',
                            `creator` bigint DEFAULT NULL COMMENT '创建人',
                            `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                            `updater` bigint DEFAULT NULL COMMENT '更新人',
                            `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                            PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='平台';

-- 6. 角色表
CREATE TABLE `role` (
                        `id` bigint NOT NULL AUTO_INCREMENT,
                        `code` varchar(50) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '编码;',
                        `name` varchar(100) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '角色名',
                        `data_scope` tinyint DEFAULT 1 COMMENT '数据权限范围 1=本部门 2=自定义...',
                        `memo` varchar(150) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '描述',
                        `status` int DEFAULT NULL COMMENT '状态;',
                        `deleted` int DEFAULT '0' COMMENT '逻辑删除;0 否，1 是',
                        `creator` bigint DEFAULT NULL COMMENT '创建人',
                        `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                        `updater` bigint DEFAULT NULL COMMENT '更新人',
                        `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                        PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='角色';

-- 7. 请求日志表
CREATE TABLE `request_log` (
                               `id` bigint NOT NULL AUTO_INCREMENT,
                               `requester` bigint DEFAULT NULL COMMENT '请求人',
                               `request_source` varchar(255) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '请求来源',
                               `request_device` varchar(50) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '请求设备',
                               `request_code` varchar(50) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '请求编码',
                               `request_url` varchar(150) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '请求地址',
                               `request_header` varchar(500) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '请求头',
                               `request_type` int DEFAULT NULL COMMENT '请求类型',
                               `request_param` varchar(1500) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '请求参数',
                               `request_body` varchar(2000) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '请求报文',
                               `session` varchar(2000) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '会话',
                               `cache` varchar(2000) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '缓存',
                               `localstorage` varchar(2000) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '浏览器本地缓存',
                               `response_header` varchar(500) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '响应头',
                               `response_body` varchar(2000) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '响应报文',
                               `response_type` int DEFAULT NULL COMMENT '响应类型',
                               `response_time` varchar(23) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '响应时间',
                               `creator` bigint DEFAULT NULL COMMENT '创建人',
                               `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                               PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='请求日志';

-- 8. 快码类型表
CREATE TABLE `sys_code_type` (
                                    `id` bigint NOT NULL AUTO_INCREMENT,
                                    `tenant_id` bigint NOT NULL DEFAULT 0 COMMENT '租户ID',
                                    `code` varchar(50) COLLATE utf8mb4_general_ci NOT NULL COMMENT '快码类型编码',
                                    `name` varchar(100) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '快码类型名称',
                                    `status` int DEFAULT '1' COMMENT '状态 1启用 0禁用',
                                    `memo` varchar(150) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '备注',
                                    `deleted` int DEFAULT '0' COMMENT '逻辑删除 0否，1是',
                                    `creator` bigint DEFAULT NULL COMMENT '创建人',
                                    `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                                    `updater` bigint DEFAULT NULL COMMENT '更新人',
                                    `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                                    PRIMARY KEY (`id`),
                                    UNIQUE KEY `uniq_tenant_code_type` (`tenant_id`,`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='快码主表';

-- 9. 配置表
CREATE TABLE config_table (
                              id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
                              table_name VARCHAR(64) NOT NULL COMMENT '物理表名（数据库实际表名）',
                              config_name VARCHAR(64) NOT NULL COMMENT '配置名称（用户可读的唯一标识）',
                              description VARCHAR(255) COMMENT '配置描述（用途说明）',
                              enabled BOOLEAN DEFAULT true NOT NULL COMMENT '是否启用配置（true启用/false禁用）',
                              version INT DEFAULT 1 COMMENT '配置版本（用于乐观锁和缓存更新）',
                              `creator` bigint DEFAULT NULL COMMENT '创建人',
                              `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                              `updater` bigint DEFAULT NULL COMMENT '更新人',
                              `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                              UNIQUE(table_name, config_name),
                              INDEX idx_enabled (enabled)
) COMMENT '通用查询配置主表';

-- 10. 审计日志表
CREATE TABLE audit_log (
                           id BIGINT PRIMARY KEY AUTO_INCREMENT,
                           config_name VARCHAR(64) NOT NULL,
                           operation_type VARCHAR(20) NOT NULL,
                           parameters TEXT,
                           operator VARCHAR(64),
                           execute_time DATETIME DEFAULT CURRENT_TIMESTAMP,
                           result_code INT,
                           error_message TEXT
);

-- ============================================================================
-- 第2层:一级依赖表
-- ============================================================================

-- 11. 权限表（依赖：menu）
CREATE TABLE `permission` (
                        `id` bigint NOT NULL AUTO_INCREMENT,
                        `type` tinyint NOT NULL COMMENT '权限类型 1=菜单访问 2=元素操作 3=数据权限',
                        `apply_scope` tinyint NOT NULL COMMENT '应用范围 1=仅前端 2=仅后端 3=全端',
                        `name` varchar(50) COLLATE utf8mb4_general_ci NOT NULL COMMENT '权限名称',
                        `code` varchar(100) COLLATE utf8mb4_general_ci NOT NULL COMMENT '权限标识符（唯一）',
                        `menu_id` bigint DEFAULT NULL COMMENT '关联菜单ID',
                        `api_method` varchar(10) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '接口方法（GET/POST等）',
                        `api_path` varchar(255) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '接口路径',
                        `status` tinyint DEFAULT 1 COMMENT '状态 0=禁用 1=启用',
                        `deleted` int DEFAULT '0' COMMENT '逻辑删除;0 否，1 是',
                        `creator` bigint DEFAULT NULL COMMENT '创建人',
                        `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                        `updater` bigint DEFAULT NULL COMMENT '更新人',
                        `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                        PRIMARY KEY (`id`),
                        UNIQUE KEY `udx_code` (`code`),
                        KEY `idx_menu_id` (`menu_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='系统权限表';

-- 12. 用户表（依赖：account）
CREATE TABLE `user` (
                        `id` bigint NOT NULL AUTO_INCREMENT,
                        `account_id` bigint NOT NULL COMMENT '帐号id(唯一账号)',
                        `name` varchar(100) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '用户名',
                        `gender` int DEFAULT NULL COMMENT '性别',
                        `phone` varchar(20) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '电话',
                        `email` varchar(45) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '邮箱',
                        `country` bigint DEFAULT NULL COMMENT '国家',
                        `province` bigint DEFAULT NULL COMMENT '省',
                        `city` bigint DEFAULT NULL COMMENT '市',
                        `county` bigint DEFAULT NULL COMMENT '区/县',
                        `address` varchar(200) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '地址',
                        `status` int DEFAULT NULL COMMENT '状态',
                        `deleted` int DEFAULT '0' COMMENT '逻辑删除;0 否，1 是',
                        `creator` bigint DEFAULT NULL COMMENT '创建人',
                        `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                        `updater` bigint DEFAULT NULL COMMENT '更新人',
                        `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                        PRIMARY KEY (`id`),
                        UNIQUE KEY `uk_account_id` (`account_id`),
                        KEY `idx_account_id` (`account_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户';

-- 13. 平台快码关联表（依赖：platform, sys_code_type）
CREATE TABLE `rel_platform_code` (
                                 `id` bigint NOT NULL AUTO_INCREMENT,
                                 `platform_id` bigint DEFAULT NULL COMMENT '平台id',
                                 `code_id` bigint DEFAULT NULL COMMENT '快码表id',
                                 `describe` varchar(150) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '描述',
                                 `deleted` int DEFAULT '0' COMMENT '逻辑删除;0 否，1 是',
                                 `creator` bigint DEFAULT NULL COMMENT '创建人',
                                 `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                                 `updater` bigint DEFAULT NULL COMMENT '更新人',
                                 `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                                 PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='平台快码表';

-- ============================================================================
-- 第3层:二级依赖表
-- ============================================================================

-- 14. 用户社区关联表（依赖：user, community）
CREATE TABLE `rel_user_community` (
                                  `id` bigint NOT NULL AUTO_INCREMENT,
                                  `user_id` bigint NOT NULL COMMENT '用户id',
                                  `community_id` bigint NOT NULL COMMENT '社区id',
                                  `memo` varchar(150) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '描述',
                                  `deleted` int DEFAULT '0' COMMENT '逻辑删除;0 否，1 是',
                                  `creator` bigint DEFAULT NULL COMMENT '创建人',
                                  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                                  `updater` bigint DEFAULT NULL COMMENT '更新人',
                                  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                                  PRIMARY KEY (`id`),
                                  UNIQUE KEY `uk_user_community` (`user_id`, `community_id`),
                                  KEY `idx_user_id` (`user_id`),
                                  KEY `idx_community_id` (`community_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户社区';

-- 15. 用户社区帐号关联表（依赖：user, community, account）
CREATE TABLE `rel_user_community_account` (
                                          `id` bigint NOT NULL AUTO_INCREMENT,
                                          `user_id` bigint NOT NULL COMMENT '用户id',
                                          `community_id` bigint NOT NULL COMMENT '社区id',
                                          `account_id` bigint NOT NULL COMMENT '帐号id',
                                          `memo` varchar(150) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '描述',
                                          `deleted` int DEFAULT '0' COMMENT '逻辑删除;0 否，1 是',
                                          `creator` bigint DEFAULT NULL COMMENT '创建人',
                                          `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                                          `updater` bigint DEFAULT NULL COMMENT '更新人',
                                          `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                                          PRIMARY KEY (`id`),
                                          UNIQUE KEY `uk_user_community_account` (`user_id`, `community_id`, `account_id`),
                                          KEY `idx_user_id` (`user_id`),
                                          KEY `idx_community_id` (`community_id`),
                                          KEY `idx_account_id` (`account_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户社区帐号';

-- 16. 用户平台授权表（依赖：user, platform）
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `rel_user_platform` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `platform_id` bigint NOT NULL COMMENT '平台ID',
  `empower` tinyint NOT NULL DEFAULT '0' COMMENT '授权状态 0=未授权, 1=已授权, 2=授权过期, 3=已拒绝',
  `memo` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '描述',
  `creator` bigint DEFAULT NULL COMMENT '创建人',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updater` bigint DEFAULT NULL COMMENT '更新人',
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_platform` (`user_id`,`platform_id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_platform_id` (`platform_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='用户平台授权表';
/*!40101 SET character_set_client = @saved_cs_client */;

-- 17. 用户角色关联表（依赖：user, role）
CREATE TABLE rel_user_role(
                              `id` BIGINT NOT NULL AUTO_INCREMENT  ,
                              `user_id` BIGINT NOT NULL    COMMENT '用户id' ,
                              `role_id` BIGINT NOT NULL    COMMENT '角色id' ,
                              `deleted` INT   DEFAULT 0 COMMENT '逻辑删除;0 否，1 是' ,
                              `creator` VARCHAR(128)    COMMENT '创建人' ,
                              `created_at` DATETIME    COMMENT '创建时间' ,
                              `updater` VARCHAR(128)    COMMENT '更新人' ,
                              `updated_at` DATETIME    COMMENT '更新时间' ,
                              PRIMARY KEY (id),
                              UNIQUE KEY `uk_user_role`(user_id, role_id),
                              KEY `idx_user_id`(user_id),
                              KEY `idx_role_id`(role_id)
)  COMMENT = '用户关联角色表';

-- 18. 快码明细表（依赖：sys_code_type）
CREATE TABLE `sys_code_item` (
                                    `id` bigint NOT NULL AUTO_INCREMENT,
                                    `pid` bigint NOT NULL COMMENT '主表ID',
                                    `value` int NOT NULL COMMENT '快码值',
                                    `name` varchar(100) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '快码显示名称',
                                    `order_num` int DEFAULT '0' COMMENT '排序号',
                                    `lang_code` varchar(10) COLLATE utf8mb4_general_ci DEFAULT 'zh-CN' COMMENT '语言编码',
                                    `status` int DEFAULT '1' COMMENT '状态 1启用 0禁用',
                                    `memo` varchar(150) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '备注',
                                    `deleted` int DEFAULT '0' COMMENT '逻辑删除 0否，1是',
                                    `creator` bigint DEFAULT NULL COMMENT '创建人',
                                    `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                                    `updater` bigint DEFAULT NULL COMMENT '更新人',
                                    `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                                    PRIMARY KEY (`id`),
                                    UNIQUE KEY `uniq_master_code_lang` (`pid`,`value`,`lang_code`),
                                    KEY `idx_pid` (`pid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='快码明细表';

-- ============================================================================
-- 第4层:三级依赖表
-- ============================================================================

-- 19. 平台资源关联表（依赖：platform）
CREATE TABLE `platform_association` (
                                `id` bigint NOT NULL AUTO_INCREMENT,
                                `platform_id` bigint NOT NULL COMMENT '平台ID',
                                `object_id` bigint NOT NULL COMMENT '对象ID（用户、角色、菜单或权限的ID）',
                                `object_type` int NOT NULL COMMENT '对象类型 1-用户 2-角色 3-菜单 4-权限',
                                `status` int DEFAULT '1' COMMENT '关联状态 0-未关联 1-已关联',
                                `creator` bigint DEFAULT NULL COMMENT '创建人',
                                `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                                `updater` bigint DEFAULT NULL COMMENT '更新人',
                                `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                                PRIMARY KEY (`id`),
                                UNIQUE KEY `uk_platform_object` (`platform_id`, `object_id`, `object_type`),
                                KEY `idx_platform_id` (`platform_id`),
                                KEY `idx_object` (`object_id`, `object_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='平台资源关联表(实现平台维度权限隔离)';

-- 20. 角色菜单可见性表（依赖：role, menu）
CREATE TABLE `role_menu` (
                     `id` bigint NOT NULL AUTO_INCREMENT,
                     `role_id` bigint NOT NULL COMMENT '角色id',
                     `menu_id` bigint NOT NULL COMMENT '菜单id',
                     `creator` varchar(128) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '创建人',
                     `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                     `updater` varchar(128) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '更新人',
                     `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                     PRIMARY KEY (`id`),
                     UNIQUE KEY `uk_role_menu` (`role_id`, `menu_id`),
                     KEY `idx_role_id` (`role_id`),
                     KEY `idx_menu_id` (`menu_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='角色菜单可见性';

-- 21. 角色权限关联表（依赖：role, permission）
CREATE TABLE `role_permission` (
                       `id` bigint NOT NULL AUTO_INCREMENT,
                       `role_id` bigint NOT NULL COMMENT '角色id',
                       `permission_id` bigint NOT NULL COMMENT '权限id',
                       `creator` varchar(128) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '创建人',
                       `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                       `updater` varchar(128) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '更新人',
                       `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                       PRIMARY KEY (`id`),
                       UNIQUE KEY `uk_role_permission` (`role_id`, `permission_id`),
                       KEY `idx_role_id` (`role_id`),
                       KEY `idx_permission_id` (`permission_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='角色权限';

-- 22. 字段配置表（依赖：config_table）
CREATE TABLE config_field (
                              id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
                              config_id BIGINT NOT NULL COMMENT '关联配置ID（外键指向config_table）',
                              field_name VARCHAR(64) NOT NULL COMMENT '物理字段名（数据库实际列名）',
                              display_name VARCHAR(64) NOT NULL COMMENT '显示名称（前端展示用名称）',
                              data_type ENUM('STRING','NUMBER','DATE') NOT NULL COMMENT '数据类型（STRING字符串/NUMBER数字/DATE日期）',
                              is_queryable BOOLEAN DEFAULT false COMMENT '是否可作为查询条件（true可查询）',
                              is_result_field BOOLEAN DEFAULT true COMMENT '是否作为结果字段（true显示在结果中）',
                              is_required BOOLEAN DEFAULT false COMMENT '是否必填字段（true必须提供值）',
                              format_pattern VARCHAR(64) COMMENT '格式化规则（如：日期格式yyyy-MM-dd）',
                              default_value VARCHAR(255) COMMENT '字段默认值（支持表达式如：NOW()）',
                              sort_order INT UNSIGNED DEFAULT 0 COMMENT '显示排序（数字越小排序越靠前）',
                              `creator` bigint DEFAULT NULL COMMENT '创建人',
                              `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                              `updater` bigint DEFAULT NULL COMMENT '更新人',
                              `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                              UNIQUE(config_id, field_name),
                              KEY `idx_config_id` (config_id),
                              INDEX idx_queryable (config_id, is_queryable)
) COMMENT '字段元信息配置表';

-- ============================================================================
-- 第5层:四级依赖表
-- ============================================================================

-- 23. 查询条件关系表（依赖：config_table, config_field, query_condition自引用）
CREATE TABLE query_condition (
                                 id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键ID',
                                 config_id BIGINT NOT NULL COMMENT '关联配置ID（外键指向config_table）',
                                 parent_id BIGINT COMMENT '父条件ID（用于构建条件树，根节点为NULL）',
                                 condition_type ENUM('AND','OR') COMMENT '逻辑运算符（AND且/OR或，仅组合节点需要）',
                                 field_id BIGINT COMMENT '关联字段ID（外键指向config_field，仅叶子节点需要）',
                                 operator ENUM('=','>','<','>=','<=','LIKE','IN','BETWEEN') COMMENT '操作符（叶子节点的比较运算符）',
                                 value_string VARCHAR(255) COMMENT '字符串类型比较值',
                                 value_number DECIMAL(18,4) COMMENT '数值类型比较值',
                                 value_date DATETIME COMMENT '日期类型比较值',
                                 condition_level TINYINT UNSIGNED DEFAULT 0 COMMENT '条件层级（0表示根节点，最大允许深度）',
                                 created_at DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                                 updated_at DATETIME ON UPDATE CURRENT_TIMESTAMP COMMENT '最后更新时间',
                                 KEY `idx_config_id` (config_id),
                                 INDEX idx_parent (parent_id),
                                 INDEX idx_field_id (field_id)
) COMMENT '组合查询条件关系表';

-- 24. 第三方账号绑定表（依赖：user）
CREATE TABLE `social_binding` (
                                 `id` bigint NOT NULL AUTO_INCREMENT,
                                 `provider` varchar(50) COLLATE utf8mb4_general_ci NOT NULL COMMENT '第三方渠道;如 wechat/qq',
                                 `open_id` varchar(128) COLLATE utf8mb4_general_ci NOT NULL COMMENT '渠道内用户唯一标识',
                                 `union_id` varchar(128) COLLATE utf8mb4_general_ci DEFAULT NULL COMMENT '渠道多应用统一标识',
                                 `user_id` bigint NOT NULL COMMENT '用户ID;引用 user.id',
                                 `deleted` int DEFAULT '0' COMMENT '逻辑删除;0 否，1 是',
                                 `creator` bigint DEFAULT NULL COMMENT '创建人',
                                 `created_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                                 `updater` bigint DEFAULT NULL COMMENT '更新人',
                                 `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                                 PRIMARY KEY (`id`),
                                 UNIQUE KEY `uk_provider_open_id` (`provider`,`open_id`),
                                 KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='第三方账号绑定表';
