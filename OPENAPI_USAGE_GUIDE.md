# OpenAPI 文档使用指南

## 📄 文件说明

**文件名**: `openapi.yaml`  
**格式**: OpenAPI 3.0.3 (YAML)  
**位置**: 项目根目录

---

## 🎯 文档特点

### ✅ **完整性**
- 覆盖所有 71 个已实现的 API 接口
- 包含完整的请求/响应 schema 定义
- 详细的参数说明和示例

### ✅ **标准化**
- 遵循 OpenAPI 3.0.3 规范
- 支持主流代码生成工具
- 兼容 Swagger UI、Postman 等工具

### ✅ **实用性**
- 包含认证配置（Bearer Token）
- 清晰的接口分组（Tags）
- 丰富的数据类型定义

---

## 🚀 在前端项目中使用

### 方式 1: 使用 openapi-generator（推荐）

#### Step 1: 安装 openapi-generator

```bash
# 使用 npm
npm install @openapitools/openapi-generator-cli -g

# 或使用 Docker
docker pull openapitools/openapi-generator-cli
```

#### Step 2: 生成 TypeScript/Axios 客户端

```bash
# 生成 TypeScript + Axios 客户端
openapi-generator generate \
  -i ../iam/openapi.yaml \
  -g typescript-axios \
  -o ./src/api/iam-client \
  --additional-properties=supportsES6=true,withInterfaces=true
```

**支持的客户端类型**:
- `typescript-axios` - TypeScript + Axios
- `typescript-fetch` - TypeScript + Fetch API
- `javascript` - 纯 JavaScript
- `java` - Java (Spring)
- `python` - Python
- 更多语言查看: https://openapi-generator.tech/docs/generators

#### Step 3: 在项目中引入

```typescript
// src/api/iam-client/index.ts 会自动生成
import { AuthenticationApi, UserManagementApi } from './iam-client';

// 创建 API 实例
const authApi = new AuthenticationApi();
const userApi = new UserManagementApi();

// 配置基础 URL 和 Token
authApi.setBasePath('http://localhost:8080');

// 调用接口
async function login() {
  const response = await authApi.validateCredentials({
    account: 'admin',
    password: 'admin'
  });
  return response.data;
}

async function getUserPlatforms(token: string) {
  const response = await authApi.getUserPlatforms(undefined, {
    headers: {
      'Authorization': `Bearer ${token}`
    }
  });
  return response.data;
}
```

---

### 方式 2: 使用 Swagger Codegen

```bash
# 下载 Swagger Codegen
wget https://repo1.maven.org/maven2/io/swagger/codegen/v3/swagger-codegen-cli/3.0.46/swagger-codegen-cli-3.0.46.jar

# 生成 TypeScript 客户端
java -jar swagger-codegen-cli-3.0.46.jar generate \
  -i ../iam/openapi.yaml \
  -l typescript-axios \
  -o ./src/api/iam-client
```

---

### 方式 3: 在线生成（快速测试）

1. 访问 https://editor.swagger.io/
2. 上传或粘贴 `openapi.yaml` 内容
3. 点击 "Generate Client" 选择目标语言
4. 下载生成的代码包

---

### 方式 4: 使用 Postman 导入

1. 打开 Postman
2. 点击 "Import" → "File"
3. 选择 `openapi.yaml`
4. Postman 会自动创建 Collection
5. 设置环境变量后直接测试

---

## 📋 生成的代码结构示例

```
src/api/iam-client/
├── api.ts              # 所有 API 接口定义
├── base.ts             # 基础配置类
├── configuration.ts    # 配置管理
├── index.ts            # 导出文件
└── git_push.sh         # Git 推送脚本（可选）
```

### 主要接口类

```typescript
// 认证授权
AuthenticationApi
  - validateCredentials()
  - getUserPlatforms()
  - getPlatformMenus()
  - getPlatformPermissions()
  - getUserRoutes()
  - getCurrentUserPermissions()

// 用户管理
UserManagementApi
  - createUser()
  - updateUser()
  - deleteUser()
  - getUserProfile()
  - queryUserPage()
  - batchDeleteUsers()
  - getUserRoles()
  - assignUserRoles()
  - getUserPermissions()
  - updateUserStatus()

// 角色管理
RoleManagementApi
  - createRole()
  - updateRole()
  - deleteRole()
  - getRoleDetail()
  - queryRolePage()
  - batchDeleteRoles()
  - getRolePermissions()
  - assignRolePermissions()
  - unbindRolePermissions()
  - assignRoleUsers()
  - getRoleUsers()
  - queryRoleUsersPage()

// 菜单管理
MenuManagementApi
  - createMenu()
  - updateMenu()
  - deleteMenu()
  - getMenuDetail()
  - listMenus()
  - getMenuTree()
  - getMenuTreeByCondition()
  - getAllMenus()

// 权限管理
PermissionManagementApi
  - createPermission()
  - updatePermission()
  - deletePermission()
  - getPermissionTree()
  - queryPermissionPage()
  - refreshUserPermissions()

// 平台管理
PlatformManagementApi
  - createPlatform()
  - updatePlatform()
  - deletePlatform()
  - getPlatformDetail()
  - queryPlatformPage()
  - authorizeUser()
  - unauthorizeUser()
  - batchAuthorizeUsers()
  - batchUnauthorizeUsers()
  - getAuthorizedUsers()
  - getUserAuthorizedPlatforms()
  - isUserAuthorized()
```

---

## 🔧 自定义配置

### 添加全局拦截器

```typescript
// src/api/iam-client/custom.ts
import { Configuration, AuthenticationApi } from './index';

// 创建配置
const config = new Configuration({
  basePath: 'http://localhost:8080',
  accessToken: () => localStorage.getItem('token') || ''
});

// 创建 API 实例
export const authApi = new AuthenticationApi(config);

// 添加请求拦截器
config.fetchApi = async (url, init) => {
  // 添加 loading
  showLoading();
  
  try {
    const response = await fetch(url, init);
    
    // 处理 401 未授权
    if (response.status === 401) {
      redirectToLogin();
    }
    
    return response;
  } finally {
    hideLoading();
  }
};
```

### 封装常用方法

```typescript
// src/api/iam-client/helpers.ts
import { authApi, userApi } from './custom';

// 登录并保存 Token
export async function login(account: string, password: string) {
  const response = await authApi.validateCredentials({
    account,
    password
  });
  
  if (response.data?.code === 200) {
    // 假设响应中包含 token
    localStorage.setItem('token', response.data.token);
    return response.data.data;
  }
  
  throw new Error(response.data?.message || '登录失败');
}

// 获取当前用户信息
export async function getCurrentUser() {
  const userId = getUserIdFromToken();
  const response = await userApi.getUserProfile(userId);
  return response.data?.data;
}

// 获取平台菜单
export async function getPlatformMenus(platformId: number) {
  const response = await authApi.getPlatformMenus(platformId);
  return response.data?.data || [];
}
```

---

## 📖 接口调用示例

### 1. 用户登录

```typescript
import { authApi } from './api/iam-client/custom';

async function handleLogin() {
  try {
    const result = await authApi.validateCredentials({
      account: 'admin',
      password: 'admin'
    });
    
    if (result.data?.code === 200) {
      console.log('登录成功', result.data.data);
      // 保存用户信息和 Token
    }
  } catch (error) {
    console.error('登录失败', error);
  }
}
```

### 2. 获取平台菜单

```typescript
import { authApi } from './api/iam-client/custom';

async function loadPlatformMenus(platformId: number) {
  try {
    const result = await authApi.getPlatformMenus(platformId);
    
    if (result.data?.code === 200) {
      const menus = result.data.data;
      // 根据菜单生成路由
      generateRoutes(menus);
    }
  } catch (error) {
    if (error.response?.status === 403) {
      message.error('未授权访问该平台');
    }
  }
}
```

### 3. 为用户分配角色

```typescript
import { userApi } from './api/iam-client/custom';

async function assignRoles(userId: number, roleIds: number[]) {
  try {
    await userApi.assignUserRoles(userId, { roleIds });
    message.success('角色分配成功');
  } catch (error) {
    message.error('角色分配失败');
  }
}
```

### 4. 分页查询用户

```typescript
import { userApi } from './api/iam-client/custom';

async function loadUsers(pageIndex = 1, pageSize = 10, keyword = '') {
  try {
    const result = await userApi.queryUserPage({
      pageIndex,
      pageSize,
      name: keyword
    });
    
    if (result.data?.code === 200) {
      const { total, list } = result.data.data;
      return { total, users: list };
    }
  } catch (error) {
    console.error('查询失败', error);
    return { total: 0, users: [] };
  }
}
```

---

## 🎨 与前端框架集成

### Vue 3 + Composition API

```typescript
// composables/useAuth.ts
import { ref } from 'vue';
import { authApi } from '@/api/iam-client/custom';

export function useAuth() {
  const user = ref(null);
  const platforms = ref([]);
  
  async function login(account: string, password: string) {
    const result = await authApi.validateCredentials({
      account,
      password
    });
    
    if (result.data?.code === 200) {
      user.value = result.data.data;
      await loadPlatforms();
    }
    
    return result;
  }
  
  async function loadPlatforms() {
    const result = await authApi.getUserPlatforms();
    if (result.data?.code === 200) {
      platforms.value = result.data.data;
    }
  }
  
  return {
    user,
    platforms,
    login,
    loadPlatforms
  };
}
```

### React + Hooks

```typescript
// hooks/useAuth.ts
import { useState, useCallback } from 'react';
import { authApi } from '@/api/iam-client/custom';

export function useAuth() {
  const [user, setUser] = useState(null);
  const [platforms, setPlatforms] = useState([]);
  
  const login = useCallback(async (account: string, password: string) => {
    const result = await authApi.validateCredentials({
      account,
      password
    });
    
    if (result.data?.code === 200) {
      setUser(result.data.data);
      await loadPlatforms();
    }
    
    return result;
  }, []);
  
  const loadPlatforms = useCallback(async () => {
    const result = await authApi.getUserPlatforms();
    if (result.data?.code === 200) {
      setPlatforms(result.data.data);
    }
  }, []);
  
  return {
    user,
    platforms,
    login,
    loadPlatforms
  };
}
```

---

## 🔍 调试技巧

### 1. 启用日志

```typescript
// 在 configuration.ts 中添加
const config = new Configuration({
  basePath: 'http://localhost:8080',
  debug: true,  // 启用调试模式
  middleware: [{
    pre: (context) => {
      console.log('Request:', context.url, context.init);
      return Promise.resolve(context);
    },
    post: (context) => {
      console.log('Response:', context.response);
      return Promise.resolve(context);
    }
  }]
});
```

### 2. 错误处理

```typescript
try {
  await api.call();
} catch (error) {
  if (error.response) {
    // 服务器返回了错误状态码
    console.error('Status:', error.response.status);
    console.error('Data:', error.response.data);
  } else if (error.request) {
    // 请求已发送但没有收到响应
    console.error('No response received');
  } else {
    // 其他错误
    console.error('Error:', error.message);
  }
}
```

---

## 📦 依赖安装

### package.json

```json
{
  "dependencies": {
    "axios": "^1.6.0",
    "@types/axios": "^0.14.0"
  },
  "devDependencies": {
    "@openapitools/openapi-generator-cli": "^2.7.0"
  }
}
```

---

## 🎯 最佳实践

1. **统一管理 API 实例**
   - 创建单独的配置文件
   - 集中管理 baseURL 和 Token

2. **封装业务逻辑**
   - 不要直接使用生成的 API
   - 封装成业务相关的 hooks/composables

3. **统一错误处理**
   - 添加全局错误拦截器
   - 统一处理 401、403 等状态码

4. **TypeScript 类型安全**
   - 充分利用生成的类型定义
   - 避免使用 any 类型

5. **缓存策略**
   - 对不常变化的数据添加缓存
   - 如菜单、权限等

---

## 📞 技术支持

- **OpenAPI 官网**: https://swagger.io/specification/
- **代码生成器**: https://openapi-generator.tech/
- **在线编辑器**: https://editor.swagger.io/

---

**祝您开发顺利！** 🚀
