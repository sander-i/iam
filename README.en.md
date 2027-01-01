# iam (Identity and Access Management Platform)

> A unified account, user, role, permission, menu and platform-resource management platform that also provides account authentication and platform-authorization backend support for the `sso` single sign-on system.

## Introduction

**iam** (Identity and Access Management) is a **platform-level account and authorization center**. It is responsible for:

- **Account & user management**: accounts (login credentials), user profiles, status, passwords, logical deletion, plus paginated queries and batch operations.
- **Roles / permissions / menus**: an RBAC permission model with menu trees, permission points, and role-resource bindings (guarded by the kisso `@Permission` annotation).
- **Multi-platform isolation**: associating and authorizing users, roles, menus and permissions per "platform", achieving platform-level data/menu isolation.
- **SSO integration**: via `sso-client` it connects to the `sso` single sign-on system; on successful login it issues AM's own kisso token (Cookie `sso` / Header `iamToken`) and supports JIT auto-provisioning.
- **Platform authorization (consent)**: exposes `X-Internal-Token`-protected `/api/v1/platform-auth/*` endpoints for `sso-server` to look up platforms and verify/record a user's platform authorization.

The backend listens on port `8080` with a unified API prefix `/api/v1`. For the full surface see [API_DOCUMENTATION.md](./API_DOCUMENTATION.md) and [openapi.yaml](./openapi.yaml) (71 implemented endpoints).

---

## Technology Stack

| Category | Choice |
| --- | --- |
| Language / Build | Java 17, Maven multi-module, Spring Boot 3.1.6, Spring Cloud 2022.0.4 |
| Persistence | MyBatis Plus 3.5.4, PageHelper 1.4.6, MySQL / MariaDB |
| Session / Token | baomidou kisso 3.9.1 (RS512 + RSA stateless Cookie) |
| Password | spring-security-crypto (bcrypt; Security filter chain intentionally disabled) |
| Cache / Discovery | Redis, Nacos (optional, dynamic config/discovery) |
| RPC | Spring Cloud OpenFeign (calls sso-client AuthClient) |
| Observability | SkyWalking (trace + logback), Spring Boot Actuator |
| Hardening | fortify |

---

## Module Structure

```
iam/
├── common/        # iam-common: shared DTO / VO / enums / Feign interfaces (AuthClient, etc.)
├── core/          # iam-core: controllers, application services, domain services, infrastructure (mapper/kisso/security)
├── docs/          # DB init scripts (password-bcrypt-migration / platform-auth-init)
├── bash/ubuntu/deploy/   # Linux deploy scripts (install_iam.sh / uninstall_iam.sh)
├── openapi.yaml   # OpenAPI 3.0.3 spec (71 endpoints)
├── db/schema.sql / db/init-data.sql  # table schema and seed data
└── docs: API_DOCUMENTATION / QUICK_START / SSO_INTEGRATION_GUIDE / OPENAPI_USAGE_GUIDE
```

---

## Core Features & Implementation

### 1. Authentication & login

- `AuthController` implements the `sso-client` `AuthClient` Feign interface; `POST /api/v1/auth/validate-credentials` validates credentials, returns a profile with roles/account/permissions, and issues a kisso token into the Cookie (also returning `token` for the decoupled frontend to put in the `iamToken` header).
- `POST /api/v1/auth/register`: self-service registration (creates account + user).
- `SSOHelper.getSSOToken` parses the token on every protected endpoint; the login state is maintained by `LoginHandlerInterceptor` / the kisso interceptor.

### 2. User / account management

- `UserController` (users): user CRUD, status changes, role/permission query & assignment, batch delete — all guarded by `@Permission("user:*")` annotations.
- `AccountController` (accounts): login verification, pagination, create/update/delete, password reset, change password, status change.

### 3. RBAC roles / permissions / menus

- `RoleController`: role CRUD, permission assign/unbind, user assign, pagination.
- `PermissionController` / `MenuController`: permission points and menu trees (including `getUserRoutes`, `getPlatformMenus` with platform-level menu isolation).

### 4. Multi-platform resource management & authorization isolation

- `PlatformController` (platforms): platform CRUD, pagination, detail, and user platform authorize/unauthorize.
- `PlatformResourceController` (`/platforms/{platformId}/resources`): associate / disassociate users, roles, menus and permissions per platform, achieving "platform-level resource isolation".
- A user's visible menus/permissions for a platform are returned isolated by `platformId` via `getPlatformMenus` / `getPlatformPermissions`.

### 5. SSO platform-authorization endpoints (called by sso-server)

- `PlatformAuthController` (`/api/v1/platform-auth/*`) is protected by an `X-Internal-Token` header check (agreed with sso-server):
  - look up a platform by `client_id` / `platformCode`;
  - `isAuthorized` checks whether a user is authorized for a platform;
  - `authorize` / `revoke` record / revoke a platform authorization (backing the SSO consent flow).

### 6. SSO integration & token takeover

- `application.yml` sets `sso.client.enabled=true` to enable `sso-client`; on successful login, `kisso-session.enabled` takes over and issues AM's own kisso token.
- **JIT provisioning** (`provision-mode: jit`): when an SSO account has no AM mapping, the `insert-sqls` automatically create `account + user + GUEST (role_id=2)`.
- `AmSsoKissoTokenCustomizer`: customizes kisso token content, loading the AM role/account/permission profile by user ID into the token.
- The SSO login callback uses the `recover` parameter to bounce back (see [SSO_INTEGRATION_GUIDE.md](./SSO_INTEGRATION_GUIDE.md)) and validates redirect URLs against a whitelist plus protocol-relative URL defenses.

### 7. OpenAPI & client generation

- `openapi.yaml` covers 71 implemented endpoints; use `openapi-generator` / Swagger Codegen / Postman to generate multi-language clients (see [OPENAPI_USAGE_GUIDE.md](./OPENAPI_USAGE_GUIDE.md)).

---

## Main Endpoints (/api/v1)

| Endpoint | Method | Description |
| --- | --- | --- |
| /auth/validate-credentials | POST | login validation, issues AM token |
| /auth/register | POST | self-service registration |
| /auth/platforms | GET | platforms the current user is authorized for |
| /auth/platform/{id}/menus | GET | platform-scoped menu tree |
| /auth/platform/{id}/permissions | GET | platform-scoped permissions |
| /auth/routes | GET | user-visible routes |
| /auth/permissions | GET | user permission points |
| /platform-auth/* | GET/POST | SSO platform authorization (internal-token protected) |
| /users, /accounts, /roles, /permissions, /menus, /platforms | CRUD | resource management & RBAC |

---

## Prerequisites (first build only)

Requirements: JDK 17 and Maven 3.9+.

`io.gitee.sander-o:{tools,bedrock,fortify}:2.1.0` and `io.gitee.sandero:sso-client:1.0.0` are not yet published to Maven Central. Install both from their public sources into your local Maven repository once before the first build:

```bash
# 1) tools 2.1.0 (matches tag v2.1.0 of github.com/sander-i/tools)
git clone --depth 1 --branch v2.1.0 https://github.com/sander-i/tools.git
mvn -B -f tools/pom.xml -DskipTests -Dgpg.skip=true install

# 2) sso-client 1.0.0 (from github.com/sander-i/sso; requires step 1)
git clone --depth 1 https://github.com/sander-i/sso.git
mvn -B -f sso/pom.xml -pl sso-client -am -DskipTests install

# 3) build iam back in this repository
mvn -B -DskipTests package
```

You can then run, test and package as described below; every other dependency comes from Maven Central.
`.github/workflows/ci.yml` performs the same source installation automatically while the artifacts are missing from Maven Central, so the build is verifiable on GitHub Actions right after pushing.

## Local Development

```bash
# Initialize the database (MySQL)
mysql -u root -p -e "CREATE DATABASE iam CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;"
mysql -u root -p iam < db/schema.sql
mysql -u root -p iam < db/init-data.sql

# Package and start (port 8080)
mvn -B -DskipTests package
java -jar core/target/iam-core-0.0.1-d01.jar
```

> Default datasource `jdbc:mysql://localhost:3306/iam` (credentials in `application.yml`); kisso uses RS512 + RSA keys (`/kisso/security/rsa/`) — prepare the jks/cert on first run.

## Testing

```bash
run-tests.bat        # Windows: run unit tests
mvn test             # Linux / Mac
```

See [QUICK_START.md](./QUICK_START.md), [API_DOCUMENTATION.md](./API_DOCUMENTATION.md) and [core/src/test/README.md](./core/src/test/README.md).

## Deployment

- `bash/ubuntu/deploy/install_am.sh`: Linux deployment (systemd service, JAR protection `chmod 500` + `chattr +i`, logrotate log rotation).
- `uninstall_am.sh` to remove; supports Ansible multi-node batch deployment.
- Health check: `curl -s http://localhost:8080/actuator/health`.
- Deploy together with `sso`: `iam.platform-auth.internal-token` must match the `sso-server` configuration.

---

## Docs Index

- API docs: [API_DOCUMENTATION.md](./API_DOCUMENTATION.md)
- Quick start: [QUICK_START.md](./QUICK_START.md)
- SSO integration: [SSO_INTEGRATION_GUIDE.md](./SSO_INTEGRATION_GUIDE.md)
- OpenAPI usage: [OPENAPI_USAGE_GUIDE.md](./OPENAPI_USAGE_GUIDE.md)
- Interface status: [INTERFACE_IMPLEMENTATION_STATUS.md](./INTERFACE_IMPLEMENTATION_STATUS.md)

---

## Contributing

1. Search existing issues first. Report security vulnerabilities privately as described in [SECURITY.md](./SECURITY.md).
2. Fork the repository (<https://github.com/sander-i/iam>), branch from `master`, and keep changes focused.
3. Run `mvn test` and `bash scripts/check-conformance.sh .` before submitting.
4. Open a pull request describing the change, related issues and how it was verified.
5. Read [CONTRIBUTING.md](./CONTRIBUTING.md) and [CODE_OF_CONDUCT.md](./CODE_OF_CONDUCT.md) before participating.

---

## License

This is a personal project released under the [MIT License](./LICENSE). It is not affiliated with any other project that shares the same name (such as AWS IAM or other repositories named `iam`).
