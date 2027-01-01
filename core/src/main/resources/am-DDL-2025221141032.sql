-- ============================================================================
-- 【已废弃】本文件已被 am/db/schema.sql + am/db/init-data.sql 取代（IAM 控制台重构）
-- 保留仅作历史参考，请勿再用于初始化数据库。
-- 依据：docs/iam-refactor.md v1.1 + docs/iam-refactor-analysis.md
-- ============================================================================


/* --------------- 创建表 --------------- */
DROP TABLE IF EXISTS user;
CREATE TABLE user(
    `id` BIGINT NOT NULL AUTO_INCREMENT  COMMENT 'id' ,
    `account_id` BIGINT    COMMENT '帐号id' ,
    `community_id` BIGINT    COMMENT '来源社区id' ,
    `name` VARCHAR(100)    COMMENT '用户名' ,
    `gender` INT    COMMENT '性别' ,
    `phone` VARCHAR(20)    COMMENT '电话' ,
    `email` VARCHAR(45)    COMMENT '邮箱' ,
    `country` BIGINT    COMMENT '国家' ,
    `province` BIGINT    COMMENT '省' ,
    `city` BIGINT    COMMENT '市' ,
    `county` BIGINT    COMMENT '区/县' ,
    `address` VARCHAR(200)    COMMENT '地址' ,
    `status` INT    COMMENT '状态' ,
    `deleted` INT   DEFAULT 0 COMMENT '逻辑删除;0 否，1 是' ,
    `creator` BIGINT    COMMENT '创建人' ,
    `created_at` DATETIME    COMMENT '创建时间' ,
    `updator` BIGINT    COMMENT '更新人' ,
    `updated_at` DATETIME    COMMENT '更新时间' ,
    PRIMARY KEY (id)
)  COMMENT = '用户';
DROP TABLE IF EXISTS role;
CREATE TABLE role(
    `id` BIGINT NOT NULL AUTO_INCREMENT  COMMENT 'id' ,
    `code` VARCHAR(50)    COMMENT '编码' ,
    `name` VARCHAR(100)    COMMENT '角色名' ,
    `memo` VARCHAR(150)    COMMENT '描述' ,
    `status` INT    COMMENT '状态' ,
    `deleted` INT   DEFAULT 0 COMMENT '逻辑删除;0 否，1 是' ,
    `creator` BIGINT    COMMENT '创建人' ,
    `created_at` DATETIME    COMMENT '创建时间' ,
    `updator` BIGINT    COMMENT '更新人' ,
    `updated_at` DATETIME    COMMENT '更新时间' ,
    PRIMARY KEY (id)
)  COMMENT = '角色';
DROP TABLE IF EXISTS menu;
CREATE TABLE menu(
    `id` BIGINT NOT NULL AUTO_INCREMENT  COMMENT 'id' ,
    `pid` BIGINT    COMMENT '上级菜单' ,
    `type` INT   DEFAULT 0 COMMENT '菜单类型;0 目录，1 菜单，2 按钮' ,
    `icon` VARCHAR(30)    COMMENT '菜单图标' ,
    `name` VARCHAR(100)    COMMENT '菜单名称' ,
    `sort` INT    COMMENT '显示排序' ,
    `display` INT   DEFAULT 1 COMMENT '显示状态;0 否，1 是' ,
    `status` INT    COMMENT '菜单状态' ,
    `route_url` VARCHAR(150)    COMMENT '路由地址' ,
    `module_url` VARCHAR(150)    COMMENT '组件路径' ,
    `permission_char` VARCHAR(50)    COMMENT '权限字符' ,
    `route_param` VARCHAR(150)    COMMENT '路由参数' ,
    `is_cached` INT   DEFAULT 0 COMMENT '是否缓存;0 否，1 是' ,
    `memo` VARCHAR(150)    COMMENT '描述' ,
    `deleted` INT   DEFAULT 0 COMMENT '逻辑删除;0 否，1 是' ,
    `creator` BIGINT    COMMENT '创建人' ,
    `created_at` DATETIME    COMMENT '创建时间' ,
    `updator` BIGINT    COMMENT '更新人' ,
    `updated_at` DATETIME    COMMENT '更新时间' ,
    PRIMARY KEY (id)
)  COMMENT = '菜单';
DROP TABLE IF EXISTS permission;
CREATE TABLE permission(
    `id` BIGINT NOT NULL AUTO_INCREMENT  COMMENT 'id' ,
    `role_id` BIGINT    COMMENT '角色id' ,
    `menu_id` BIGINT    COMMENT '菜单id' ,
    `deleted` INT   DEFAULT 0 COMMENT '逻辑删除;0 否，1 是' ,
    `creator` BIGINT    COMMENT '创建人' ,
    `created_at` DATETIME    COMMENT '创建时间' ,
    `updator` BIGINT    COMMENT '更新人' ,
    `updated_at` DATETIME    COMMENT '更新时间' ,
    PRIMARY KEY (id)
)  COMMENT = '权限';
DROP TABLE IF EXISTS account;
CREATE TABLE account(
    `id` BIGINT NOT NULL AUTO_INCREMENT  COMMENT 'id' ,
    `community_id` BIGINT    COMMENT '社区id' ,
    `account` VARCHAR(255)    COMMENT '帐号' ,
    `password` VARCHAR(255)    COMMENT '密码' ,
    `secret` VARCHAR(150)    COMMENT '密签' ,
    `status` INT    COMMENT '状态' ,
    `deleted` INT   DEFAULT 0 COMMENT '逻辑删除;0 否，1 是' ,
    `creator` BIGINT    COMMENT '创建人' ,
    `created_at` DATETIME    COMMENT '创建时间' ,
    `updator` BIGINT    COMMENT '更新人' ,
    `updated_at` DATETIME    COMMENT '更新时间' ,
    PRIMARY KEY (id)
)  COMMENT = '帐号';
DROP TABLE IF EXISTS community;
CREATE TABLE community(
    `id` BIGINT NOT NULL AUTO_INCREMENT  COMMENT 'id' ,
    `code` VARCHAR(50)    COMMENT '社区编码' ,
    `name` VARCHAR(100)    COMMENT '社区名' ,
    `memo` VARCHAR(150)    COMMENT '社区描述' ,
    `status` INT    COMMENT '社区状态' ,
    `deleted` INT   DEFAULT 0 COMMENT '逻辑删除;0 否，1 是' ,
    `creator` BIGINT    COMMENT '创建人' ,
    `created_at` DATETIME    COMMENT '创建时间' ,
    `updator` BIGINT    COMMENT '更新人' ,
    `updated_at` DATETIME    COMMENT '更新时间' ,
    PRIMARY KEY (id)
)  COMMENT = '社区';
DROP TABLE IF EXISTS platform;
CREATE TABLE platform(
    `id` BIGINT NOT NULL AUTO_INCREMENT  COMMENT 'id' ,
    `code` VARCHAR(50)    COMMENT '平台编码' ,
    `name` VARCHAR(100)    COMMENT '平台名' ,
    `type` INT    COMMENT '平台类型' ,
    `app_id` VARCHAR(255)    COMMENT '平台id;随机生成id' ,
    `app_secret` VARCHAR(255)    COMMENT '平台密签;md5 处理 app_id 转 base64' ,
    `status` INT    COMMENT '平台状态' ,
    `memo` VARCHAR(150)    COMMENT '平台描述' ,
    `deleted` INT   DEFAULT 0 COMMENT '逻辑删除;0 否，1 是' ,
    `creator` BIGINT    COMMENT '创建人' ,
    `created_at` DATETIME    COMMENT '创建时间' ,
    `updator` BIGINT    COMMENT '更新人' ,
    `updated_at` DATETIME    COMMENT '更新时间' ,
    PRIMARY KEY (id)
)  COMMENT = '平台';
DROP TABLE IF EXISTS business_log;
CREATE TABLE business_log(
    `id` BIGINT NOT NULL AUTO_INCREMENT  COMMENT 'id' ,
    `module` VARCHAR(255)    COMMENT '模块' ,
    `data` VARCHAR(255)    COMMENT '操作' ,
    `change_content` VARCHAR(2000)    COMMENT '变更' ,
    `bid` VARCHAR(64)    COMMENT '业务id' ,
    `creator` BIGINT    COMMENT '创建人' ,
    `created_at` DATETIME    COMMENT '创建时间' ,
    PRIMARY KEY (id)
)  COMMENT = '业务日志';
DROP TABLE IF EXISTS request_log;
CREATE TABLE request_log(
    `id` BIGINT NOT NULL AUTO_INCREMENT  COMMENT 'id' ,
    `requestor` BIGINT    COMMENT '请求人' ,
    `request_url` VARCHAR(150)    COMMENT '请求地址' ,
    `request_source` VARCHAR(255)    COMMENT '请求来源' ,
    `request_device` VARCHAR(50)    COMMENT '请求设备' ,
    `request_time` DATETIME    COMMENT '请求时间' ,
    `request_header` VARCHAR(500)    COMMENT '请求头' ,
    `request_type` INT    COMMENT '请求类型' ,
    `request_param` VARCHAR(1500)    COMMENT '请求参数' ,
    `request_body` VARCHAR(2000)    COMMENT '请求报文' ,
    `session` VARCHAR(2000)    COMMENT '会话' ,
    `cache` VARCHAR(2000)    COMMENT '缓存' ,
    `localstorage` VARCHAR(2000)    COMMENT '浏览器本地缓存' ,
    `response_time` DATETIME    COMMENT '响应时间' ,
    `response_header` VARCHAR(500)    COMMENT '响应头' ,
    `response_body` VARCHAR(2000)    COMMENT '响应报文' ,
    `response_type` INT    COMMENT '响应类型' ,
    `creator` BIGINT    COMMENT '创建人' ,
    `created_at` DATETIME    COMMENT '创建时间' ,
    `updator` BIGINT    COMMENT '更新人' ,
    `updated_at` DATETIME    COMMENT '更新时间' ,
    PRIMARY KEY (id)
)  COMMENT = '请求日志';
DROP TABLE IF EXISTS rel_user_platform;
CREATE TABLE rel_user_platform(
    `id` BIGINT NOT NULL AUTO_INCREMENT  COMMENT 'id' ,
    `user_id` BIGINT    COMMENT '用户id' ,
    `platform_id` BIGINT    COMMENT '平台id' ,
    `empower` INT   DEFAULT 0 COMMENT '授权;0 否，1 是' ,
    `memo` VARCHAR(150)    COMMENT '描述' ,
    `deleted` INT   DEFAULT 0 COMMENT '逻辑删除;0 否，1 是' ,
    `creator` BIGINT    COMMENT '创建人' ,
    `created_at` DATETIME    COMMENT '创建时间' ,
    `updator` BIGINT    COMMENT '更新人' ,
    `updated_at` DATETIME    COMMENT '更新时间' ,
    PRIMARY KEY (id)
)  COMMENT = '用户平台';
DROP TABLE IF EXISTS rel_user_community;
CREATE TABLE rel_user_community(
    `id` BIGINT NOT NULL AUTO_INCREMENT  COMMENT 'id' ,
    `user_id` BIGINT    COMMENT '用户id' ,
    `community_id` BIGINT    COMMENT '社区id' ,
    `memo` VARCHAR(150)    COMMENT '描述' ,
    `deleted` INT   DEFAULT 0 COMMENT '逻辑删除;0 否，1 是' ,
    `creator` BIGINT    COMMENT '创建人' ,
    `created_at` DATETIME    COMMENT '创建时间' ,
    `updator` BIGINT    COMMENT '更新人' ,
    `updated_at` DATETIME    COMMENT '更新时间' ,
    PRIMARY KEY (id)
)  COMMENT = '用户社区';
DROP TABLE IF EXISTS rel_user_community_account;
CREATE TABLE rel_user_community_account(
    `id` BIGINT NOT NULL AUTO_INCREMENT  COMMENT 'id' ,
    `user_id` BIGINT    COMMENT '用户id' ,
    `community_id` BIGINT    COMMENT '社区id' ,
    `account_id` BIGINT    COMMENT '帐号id' ,
    `memo` VARCHAR(150)    COMMENT '描述' ,
    `deleted` INT   DEFAULT 0 COMMENT '逻辑删除;0 否，1 是' ,
    `creator` BIGINT    COMMENT '创建人' ,
    `created_at` DATETIME    COMMENT '创建时间' ,
    `updator` BIGINT    COMMENT '更新人' ,
    `updated_at` DATETIME    COMMENT '更新时间' ,
    PRIMARY KEY (id)
)  COMMENT = '用户社区帐号';
DROP TABLE IF EXISTS rel_user_role;
CREATE TABLE rel_user_role(
    `id` BIGINT NOT NULL AUTO_INCREMENT  COMMENT 'id' ,
    `user_id` BIGINT    COMMENT '用户id' ,
    `role_id` BIGINT    COMMENT '角色id' ,
    `deleted` INT   DEFAULT 0 COMMENT '逻辑删除;0 否，1 是' ,
    `creator` VARCHAR(128)    COMMENT '创建人' ,
    `created_at` DATETIME    COMMENT '创建时间' ,
    `updator` VARCHAR(128)    COMMENT '更新人' ,
    `updated_at` DATETIME    COMMENT '更新时间' ,
    PRIMARY KEY (id)
)  COMMENT = '用户关联角色表';
