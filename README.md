# iam（用户管理平台 / Identity and Access Management）

> 统一的账号、用户、角色、权限、菜单与平台资源管理平台，并为 `sso` 单点登录系统提供账号鉴权与平台授权后端支撑。

## 项目简介

**iam**（Identity and Access Management）是一套**平台级账号与授权中心**。它负责：

- **账号与用户管理**：账号（登录凭证）、用户资料、状态、密码、逻辑删除，以及分页查询与批量操作。
- **角色 / 权限 / 菜单**：RBAC 权限模型，菜单树、权限点与角色的资源绑定（含 kisso `@Permission` 注解鉴权）。
- **多平台隔离**：以「平台（platform）」为维度对用户、角色、菜单、权限做资源关联与授权，实现平台级数据/菜单隔离。
- **SSO 对接**：通过 `sso-client` 接入 `sso` 单点登录，登录成功后签发 IAM 自有 kisso 令牌（Cookie `sso` / Header `iamToken`），并支持 JIT 自动建号。
- **平台授权（consent）**：提供内部令牌保护的 `/api/v1/platform-auth/*` 接口，供 `sso-server` 查询平台、校验/记录用户对平台的授权。

后端默认端口 `8080`，API 统一前缀 `/api/v1`；完整接口见 [API_DOCUMENTATION.md](./API_DOCUMENTATION.md) 与 [openapi.yaml](./openapi.yaml)（71 个已实现接口）。

---

## 技术栈

| 分类 | 选型 |
| --- | --- |
| 语言 / 构建 | Java 17、Maven 多模块、Spring Boot 3.1.6、Spring Cloud 2022.0.4 |
| 持久层 | MyBatis Plus 3.5.4、PageHelper 1.4.6、MySQL / MariaDB |
| 会话 / 令牌 | baomidou kisso 3.9.1（RS512 + RSA 无状态 Cookie） |
| 密码加密 | spring-security-crypto（bcrypt，不启用 Security 过滤链） |
| 缓存 / 注册中心 | Redis、Nacos（可选，动态配置/发现） |
| 服务调用 | Spring Cloud OpenFeign（对接 sso-client 的 AuthClient） |
| 可观测 | SkyWalking（trace + logback）、Spring Boot Actuator |
| 加固 | fortify |

---

## 模块结构

```
iam/
├── common/        # iam-common：公共 DTO / VO / 枚举 / Feign 接口（AuthClient 等）
├── core/          # iam-core：控制层、应用服务、领域服务、基础设施（mapper/kisso/security）
├── docs/          # 数据库初始化脚本（password-bcrypt-migration / platform-auth-init）
├── bash/ubuntu/deploy/   # Linux 部署脚本（install_iam.sh / uninstall_iam.sh）
├── openapi.yaml   # OpenAPI 3.0.3 规约（71 接口）
├── db/schema.sql / db/init-data.sql  # 表结构与初始化数据
└── 各类文档：API_DOCUMENTATION / QUICK_START / SSO_INTEGRATION_GUIDE / OPENAPI_USAGE_GUIDE
```

---

## 核心功能与实现

### 1. 认证与登录

- `AuthController` 实现 `sso-client` 的 `AuthClient` Feign 接口；`POST /api/v1/auth/validate-credentials` 校验账号密码，返回含角色/账号/权限的用户资料，并签发 kisso 令牌写入 Cookie（同时回传 `token` 供前后端分离模式放入 `iamToken` 请求头）。
- `POST /api/v1/auth/register`：自助注册（创建账号 + 用户）。
- `SSOHelper.getSSOToken` 在所有受保护接口解析令牌；登录态由 `LoginHandlerInterceptor` / kisso 拦截器维护。

### 2. 用户 / 账号管理

- `UserController`（users）：用户增删改查、状态变更、角色与权限查询/分配、批量删除，全部以 `@Permission("user:*")` 注解保护。
- `AccountController`（accounts）：账号登录校验、分页、创建/修改/删除、重置密码、修改密码、状态变更。

### 3. RBAC 角色 / 权限 / 菜单

- `RoleController`：角色 CRUD、权限分配/解绑、用户分配、分页。
- `PermissionController` / `MenuController`：权限点、菜单树（含 `getUserRoutes`、`getPlatformMenus` 平台维度菜单隔离）。

### 4. 多平台资源管理与授权隔离

- `PlatformController`（platforms）：平台 CRUD、分页、平台详情、用户平台授权/取消授权。
- `PlatformResourceController`（`/platforms/{platformId}/resources`）：按平台维度关联/解绑用户、角色、菜单、权限，实现「平台级资源隔离」。
- 用户在某平台可见的菜单/权限由 `getPlatformMenus` / `getPlatformPermissions` 按 `platformId` 隔离返回。

### 5. SSO 平台授权接口（供 sso-server 调用）

- `PlatformAuthController`（`/api/v1/platform-auth/*`）以 `X-Internal-Token` 请求头校验（与 sso-server 约定）保护：
  - 按 `client_id` / `platformCode` 查询平台；
  - `isAuthorized` 校验用户是否已授权某平台；
  - `authorize` / `revoke` 记录/撤销平台授权（对应 SSO 的 consent 流程）。

### 6. SSO 接入与令牌接管

- `application.yml` 中 `sso.client.enabled=true` 启用 `sso-client`；登录成功通过 `kisso-session.enabled` 接管并签发 IAM 自有 kisso 令牌。
- **JIT 建号**（`provision-mode: jit`）：SSO 账号在 IAM 无映射时，自动执行 `insert-sqls` 创建 `account + user + GUEST(role_id=2)`。
- `AmSsoKissoTokenCustomizer`：自定义 kisso 令牌内容，按用户 ID 加载 IAM 角色/账号/权限 profile 写入令牌。
- SSO 登录回调采用 `recover` 参数回跳（详见 [SSO_INTEGRATION_GUIDE.md](./SSO_INTEGRATION_GUIDE.md)），并对重定向地址做白名单 + 协议相对 URL 防护。

### 7. 开放接口与客户端生成

- `openapi.yaml` 覆盖 71 个已实现接口，可用 `openapi-generator` / Swagger Codegen / Postman 生成多语言客户端（见 [OPENAPI_USAGE_GUIDE.md](./OPENAPI_USAGE_GUIDE.md)）。

---

## 主要接口（/api/v1）

| 接口 | 方法 | 说明 |
| --- | --- | --- |
| /auth/validate-credentials | POST | 登录校验，签发 IAM 令牌 |
| /auth/register | POST | 自助注册 |
| /auth/platforms | GET | 当前用户已授权平台列表 |
| /auth/platform/{id}/menus | GET | 平台维度菜单树 |
| /auth/platform/{id}/permissions | GET | 平台维度权限 |
| /auth/routes | GET | 用户可见路由 |
| /auth/permissions | GET | 用户权限点 |
| /platform-auth/* | GET/POST | SSO 平台授权（内部令牌保护） |
| /users, /accounts, /roles, /permissions, /menus, /platforms | CRUD | 资源管理与 RBAC |

---

## 前置依赖（首次构建前）

环境要求：JDK 17、Maven 3.9+。

`io.gitee.sander-o:{tools,bedrock,fortify}:2.1.0` 与 `io.gitee.sandero:sso-client:1.0.0` 尚未发布到 Maven Central，首次构建前需先从公开源码把它们安装到本地 Maven 仓库（只需一次）：

```bash
# 1) tools 2.1.0（对应 github.com/sander-i/tools 的 v2.1.0 标签）
git clone --depth 1 --branch v2.1.0 https://github.com/sander-i/tools.git
mvn -B -f tools/pom.xml -DskipTests -Dgpg.skip=true install

# 2) sso-client 1.0.0（来自 github.com/sander-i/sso，需先完成上一步）
git clone --depth 1 https://github.com/sander-i/sso.git
mvn -B -f sso/pom.xml -pl sso-client -am -DskipTests install

# 3) 回到 iam 仓库构建
mvn -B -DskipTests package
```

完成后即可按下方步骤本地运行、测试与打包；除上述两个本地安装的构件外，其余依赖均来自 Maven Central。
`.github/workflows/ci.yml` 会在 Maven Central 尚查不到这两个构件时自动执行同样的源码安装，因此推送后可直接在 GitHub Actions 上验证构建。

## 本地开发

```bash
# 初始化数据库（MySQL）
mysql -u root -p -e "CREATE DATABASE iam CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;"
mysql -u root -p iam < db/schema.sql
mysql -u root -p iam < db/init-data.sql

# 打包并启动（端口 8080）
mvn -B -DskipTests package
java -jar core/target/iam-core-0.0.1-d01.jar
```

> 默认数据源 `jdbc:mysql://localhost:3306/iam`（账号/密码见 `application.yml`）；kisso 使用 RS512 + RSA 密钥（`/kisso/security/rsa/`），首次运行需准备 jks/cert。

## 测试

```bash
run-tests.bat        # Windows 运行单元测试
mvn test             # Linux / Mac
```

详见 [QUICK_START.md](./QUICK_START.md)、[API_DOCUMENTATION.md](./API_DOCUMENTATION.md) 与 [core/src/test/README.md](./core/src/test/README.md)。

## 部署

- `bash/ubuntu/deploy/install_am.sh`：Linux 部署（systemd 服务、JAR 保护 `chmod 500` + `chattr +i`、logrotate 日志轮转）。
- `uninstall_am.sh` 卸载；支持 Ansible 多节点批量部署。
- 健康检查：`curl -s http://localhost:8080/actuator/health`。
- 与 `sso` 配合部署：`iam.platform-auth.internal-token` 必须与 `sso-server` 配置保持一致。

---

## 目录与文档索引

- API 文档：[API_DOCUMENTATION.md](./API_DOCUMENTATION.md)
- 快速开始：[QUICK_START.md](./QUICK_START.md)
- SSO 接入：[SSO_INTEGRATION_GUIDE.md](./SSO_INTEGRATION_GUIDE.md)
- OpenAPI 使用：[OPENAPI_USAGE_GUIDE.md](./OPENAPI_USAGE_GUIDE.md)
- 接口状态：[INTERFACE_IMPLEMENTATION_STATUS.md](./INTERFACE_IMPLEMENTATION_STATUS.md)

---

## 如何贡献

1. 先搜索已有 Issue，避免重复；安全漏洞请按 [SECURITY.md](./SECURITY.md) 私下报告，不要公开提 Issue。
2. Fork 仓库（<https://github.com/sander-i/iam>），基于 `master` 创建分支，改动保持聚焦。
3. 提交前运行 `mvn test` 与 `bash scripts/check-conformance.sh .`，确保通过。
4. 提交 PR 并说明改动内容、关联 Issue 与验证方式。
5. 参与前请阅读 [CONTRIBUTING.md](./CONTRIBUTING.md) 与 [CODE_OF_CONDUCT.md](./CODE_OF_CONDUCT.md)。

---

## 许可证

本项目为个人独立项目，采用 MIT License 开源，详见仓库 [LICENSE](./LICENSE) 文件。本项目与其它同名项目（如 AWS IAM 或 GitHub 上的同名仓库）无任何关联。
