# IAM 平台授权管理系统 - 快速开始指南

## 🚀 5分钟快速上手

### 第一步：初始化数据库

```bash
# 1. 创建数据库
mysql -u root -p -e "CREATE DATABASE iam CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;"

# 2. 执行表结构
mysql -u root -p iam < db/schema.sql

# 3. 执行初始化数据
mysql -u root -p iam < db/init-data.sql
```

### 第二步：启动应用

```bash
# 进入项目目录
cd <workspace>\iam

# 启动应用
mvn spring-boot:run

# 或者在 IDEA 中运行 AmApplication.java
```

等待应用启动完成，看到以下日志表示成功：
```
Started AmApplication in X.XXX seconds
```

### 第三步：测试登录接口

使用 curl 或 Postman 测试登录：

```bash
curl -X POST http://localhost:8080/api/v1/auth/validate-credentials \
  -H "Content-Type: application/json" \
  -d '{"account":"admin","password":"admin"}'
```

**预期响应**:
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "userId": 1,
    "name": "admin",
    "email": "admin@example.com",
    ...
  }
}
```

### 第四步：获取平台菜单和权限

假设已登录拿到令牌并存入环境变量 `IAM_TOKEN`，平台ID为 `1`：

```bash
# 获取平台菜单
curl http://localhost:8080/api/v1/auth/platform/1/menus \
  -H "Authorization: Bearer $IAM_TOKEN"

# 获取平台权限
curl http://localhost:8080/api/v1/auth/platform/1/permissions \
  -H "Authorization: Bearer $IAM_TOKEN"
```

---

## 📚 文档索引

### 1. API 文档
📄 [API_DOCUMENTATION.md](./API_DOCUMENTATION.md)
- 完整的接口说明
- 请求/响应示例
- 错误码说明
- 最佳实践

### 2. Postman 集合
📦 [AM_API_Collection.postman_collection.json](./AM_API_Collection.postman_collection.json)

**导入步骤**:
1. 打开 Postman
2. 点击 "Import"
3. 选择文件 `AM_API_Collection.postman_collection.json`
4. 设置环境变量：
   - `baseUrl`: `http://localhost:8080`
   - `token`: 登录后获取的 Token
   - `platformId`: `1`（默认平台）

### 3. 单元测试
🧪 [core/src/test/README.md](./core/src/test/README.md)

**运行测试**:
```bash
# Windows
run-tests.bat

# Linux/Mac
mvn test
```

---

## 🎯 核心功能演示

### 场景：多平台权限隔离

#### 1. 创建两个平台

```bash
# 平台A
POST /platforms
{
  "code": "PLATFORM_A",
  "name": "平台A",
  "type": 1,
  "status": 1
}

# 平台B
POST /platforms
{
  "code": "PLATFORM_B",
  "name": "平台B",
  "type": 1,
  "status": 1
}
```

#### 2. 为用户授权两个平台

```bash
POST /user-platforms/batch-authorize
{
  "userId": 1,
  "platformIds": [1, 2]
}
```

#### 3. 为不同平台配置不同的菜单

```bash
# 平台A只关联菜单1,2,3
POST /platform-associations
{
  "platformId": 1,
  "objectId": 1,
  "objectType": 3,
  "status": 1
}

# 平台B只关联菜单4,5,6
POST /platform-associations
{
  "platformId": 2,
  "objectId": 4,
  "objectType": 3,
  "status": 1
}
```

#### 4. 验证平台隔离效果

```bash
# 获取平台A的菜单（只返回1,2,3）
GET /api/v1/auth/platform/1/menus

# 获取平台B的菜单（只返回4,5,6）
GET /api/v1/auth/platform/2/menus
```

---

## 🔧 常见问题

### Q1: 启动失败，提示数据库连接错误？

**解决方案**:
```sql
-- 检查 MySQL 服务是否启动
SHOW STATUS LIKE 'uptime';

-- 检查数据库是否存在
SHOW DATABASES LIKE 'iam';

-- 检查用户权限
SELECT user, host FROM mysql.user WHERE user='root';
```

### Q2: 登录后获取不到 Token？

**解决方案**:
1. 检查账号密码是否正确（本仓库**不提供默认口令**，`db/init-data.sql` 中该列是占位符，需按文件末尾【默认口令】说明自行生成密文）
2. 查看应用日志是否有错误信息
3. 确认 SSO 配置是否正确

### Q3: 获取平台菜单返回空列表？

**解决方案**:
检查以下几点：
```sql
-- 1. 用户是否已授权该平台
SELECT * FROM rel_user_platform WHERE user_id = 1 AND platform_id = 1;

-- 2. 用户是否有角色
SELECT * FROM rel_user_role WHERE user_id = 1;

-- 3. 角色是否有关联菜单
SELECT * FROM role_menu WHERE role_id IN (SELECT role_id FROM rel_user_role WHERE user_id = 1);

-- 4. 菜单是否关联到平台
SELECT * FROM platform_association 
WHERE platform_id = 1 AND object_type = 3;
```

### Q4: 如何修改默认端口？

**解决方案**:
编辑 `core/src/main/resources/application.yml`:
```yaml
server:
  port: 8080  # 修改为其他端口
```

---

## 📊 系统架构

```
┌─────────────────────────────────────────────┐
│           前端应用 (Vue/React)               │
└──────────────┬──────────────────────────────┘
               │ HTTP + JWT Token
               ↓
┌─────────────────────────────────────────────┐
│         AuthController (认证层)              │
│  - 登录验证                                  │
│  - Token 生成                                │
│  - 平台切换                                  │
└──────────────┬──────────────────────────────┘
               │
               ↓
┌─────────────────────────────────────────────┐
│       Application Service (应用层)           │
│  - MenuAppService                           │
│  - PermissionAppService                     │
│  - UserPlatformAppService                   │
└──────────────┬──────────────────────────────┘
               │
               ↓
┌─────────────────────────────────────────────┐
│        Domain Service (领域层)               │
│  - 业务逻辑处理                              │
│  - 平台权限隔离算法                          │
└──────────────┬──────────────────────────────┘
               │
               ↓
┌─────────────────────────────────────────────┐
│      Infrastructure (基础设施层)             │
│  - MyBatis Plus (数据访问)                   │
│  - MySQL (数据存储)                          │
│  - Redis (缓存，可选)                        │
└─────────────────────────────────────────────┘
```

---

## 🎓 学习路径

### 初级（1-2天）
1. ✅ 完成数据库初始化
2. ✅ 启动应用并测试登录
3. ✅ 阅读 API 文档，了解基本接口
4. ✅ 使用 Postman 测试核心接口

### 中级（3-5天）
1. ✅ 理解平台权限隔离机制
2. ✅ 创建多个平台和用户
3. ✅ 配置不同平台的菜单和权限
4. ✅ 运行单元测试，理解测试逻辑

### 高级（1-2周）
1. ✅ 阅读源码，理解核心实现
2. ✅ 扩展新功能（如社区管理）
3. ✅ 优化性能（添加缓存）
4. ✅ 部署到生产环境

---

## 📞 获取帮助

- **API 文档**: [API_DOCUMENTATION.md](./API_DOCUMENTATION.md)
- **测试指南**: [core/src/test/README.md](./core/src/test/README.md)
- **版本规划**: 参考项目 README

---

## 🎉 下一步

1. **阅读完整 API 文档**: [API_DOCUMENTATION.md](./API_DOCUMENTATION.md)
2. **导入 Postman 集合**: [AM_API_Collection.postman_collection.json](./AM_API_Collection.postman_collection.json)
3. **运行单元测试**: `run-tests.bat`
4. **开始开发**: 根据需求扩展功能

**祝您使用愉快！** 🚀
