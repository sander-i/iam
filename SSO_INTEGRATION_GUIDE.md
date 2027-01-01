# SSO 登录集成指南

## 📋 概述

本文档说明如何在 SSO 登录成功后，让 AM 系统自动写入自己的 Token 到 Cookie。

---

## 🔄 完整流程

```
┌──────────┐      ┌──────────┐      ┌──────────┐      ┌──────────┐
│ AM 前端   │      │ SSO 前端  │      │ SSO 后端  │      │ AM 后端   │
└────┬─────┘      └────┬─────┘      └────┬─────┘      └────┬─────┘
     │                  │                  │                  │
     │ 1.用户访问        │                  │                  │
     │ example.com/iam/    │                  │                  │
     │ dashboard        │                  │                  │
     │                  │                  │                  │
     │ 2.检测未登录      │                  │                  │
     ├─────────────────>│                  │                  │
     │                  │                  │                  │
     │ 3.构造SSO登录URL  │                  │                  │
     │ ?recover=        │                  │                  │
     │ example.com/iam/    │                  │                  │
     │ callback?        │                  │                  │
     │ redirect=        │                  │                  │
     │ example.com/iam/    │                  │                  │
     │ dashboard        │                  │                  │
     ├─────────────────>│                  │                  │
     │                  │                  │                  │
     │ 4.SSO登录页面     │                  │                  │
     │<─────────────────┤                  │                  │
     │                  │                  │                  │
     │ 5.用户输入账号密码                   │                  │
     ├─────────────────>│                  │                  │
     │                  │                  │                  │
     │                  │ 6.验证成功        │                  │
     │                  ├─────────────────>│                  │
     │                  │                  │                  │
     │                  │ 7.生成SSO Token   │                  │
     │                  │ 8.写入SSO Cookie  │                  │
     │                  │                  │                  │
     │ 9.重定向到AM前端                      │                  │
     │ example.com/iam/    │                  │                  │
     │ callback?        │                  │                  │
     │ redirect=        │                  │                  │
     │ example.com/iam/    │                  │                  │
     │ dashboard        │                  │                  │
     │<─────────────────┤                  │                  │
     │                  │                  │                  │
     │ 10.调用后端接口                       │                  │
     │ POST /iam/api/v1/ │                  │                  │
     │ auth/sso/        │                  │                  │
     │ callback         │                  ├─────────────────>│
     │                  │                  │                  │
     │                  │                  │ 11.读取SSO Token │
     │                  │                  │ 12.Kisso生成     │
     │                  │                  │    AM Token      │
     │                  │                  │ 13.写入AM Cookie │
     │                  │                  │                  │
     │ 14.返回成功       │                  │                  │
     │<─────────────────────────────────────┤                  │
     │                  │                  │                  │
     │ 15.重定向回原页面                     │                  │
     │ /dashboard       │                  │                  │
     │                  │                  │                  │
     │ 16.携带AM Token 访问API                 │                  │
     ├───────────────────────────────────────────────────────>│
     │                  │                  │                  │
```

**关键点**:
1. **SSO 使用 `recover` 参数** - SSO 系统的回调参数名是 `recover`
2. **recover 值包含 AM 前端回调地址** - `example.com/iam/callback?redirect=原始路径`
3. **SSO 重定向到 AM 前端** - 不是直接到后端
4. **AM 前端调用后端 API** - POST `/iam/api/v1/auth/sso/callback`
5. **后端从 Cookie 读取 SSO Token** - Kisso 自动验证并生成 AM Token
6. **前端根据返回结果跳转** - 重定向回原始访问页面

---

## 🔒 安全防护

### 开放重定向漏洞防护

AM 后端实现了严格的重定向 URL 验证机制：

#### **1. 白名单域名检查**

```java
// 只允许重定向到以下域名
String[] allowedDomains = {
    "localhost",
    "127.0.0.1",
    "yourdomain.com",      // 您的生产域名
    "*.yourdomain.com"     // 支持子域名
};
```

#### **2. 相对路径限制**

- ✅ 允许：`/dashboard`, `/user/profile?id=123`
- ❌ 拒绝：`//evil.com/phishing`（协议相对 URL）

#### **3. 绝对 URL 验证**

```java
// 如果是绝对 URL，必须通过白名单检查
if (redirectUrl.startsWith("http://") || redirectUrl.startsWith("https://")) {
    if (!isAllowedDomain(redirectUrl)) {
        return "/"; // 重定向到首页
    }
}
```

#### **攻击示例与防护**

**攻击尝试 1**：钓鱼网站
```
http://localhost:8080/api/v1/auth/sso/callback?redirect=http://evil.com/phishing
```
✅ **防护**：域名不在白名单中，重定向到首页

**攻击尝试 2**：协议相对 URL
```
http://localhost:8080/api/v1/auth/sso/callback?redirect=//evil.com/phishing
```
✅ **防护**：检测到 `//` 开头，拒绝并重定向到首页

**正常请求**：
```
http://localhost:8080/api/v1/auth/sso/callback?redirect=/dashboard?id=123
```
✅ **通过**：相对路径，直接重定向

---

### 配置白名单

在 `AuthController.java` 中修改允许的域名：

```java
private boolean isAllowedDomain(String url) {
    String[] allowedDomains = {
        "localhost",
        "127.0.0.1",
        "your-production-domain.com",  // 替换为您的实际域名
        "*.your-production-domain.com" // 支持子域名
    };
    // ...
}
```

---

---

## 💡 URL 构造详解

### 完整流程示例

假设用户访问：`https://example.com/iam/dashboard?id=123`

#### Step 1: AM 前端检测到未登录

```typescript
// 当前路径
const originalPath = '/iam/dashboard?id=123';
```

#### Step 2: 构造 recover 参数

```typescript
// AM 前端回调地址
const amCallbackUrl = 'https://example.com/iam/callback';

// recover 值 = AM 前端回调地址 + ?redirect=原始路径
const recoverValue = `${amCallbackUrl}?redirect=${encodeURIComponent(originalPath)}`;
// 结果: https://example.com/iam/callback?redirect=%2Fam%2Fdashboard%3Fid%3D123
```

#### Step 3: 构造 SSO 登录地址

```typescript
const ssoLoginUrl = `https://sso.example.com/login?recover=${encodeURIComponent(recoverValue)}`;
// 结果: https://sso.example.com/login?recover=https%3A%2F%2Fexample.com%2Fam%2Fcallback%3Fredirect%3D%252Fam%252Fdashboard%253Fid%253D123
```

#### Step 4: 用户跳转到 SSO 登录

浏览器访问上面的 `ssoLoginUrl`

#### Step 5-8: SSO 登录流程

用户在 SSO 系统输入账号密码，SSO 后端验证成功后：
- 生成 SSO Token
- 写入 SSO Cookie（域名: `.example.com`）

#### Step 9: SSO 重定向到 AM 前端

SSO 前端重定向到：
```
https://example.com/iam/callback?redirect=%2Fam%2Fdashboard%3Fid%3D123
```

#### Step 10: AM 前端调用后端接口

AM 前端 `callback` 页面加载后，调用后端 API：

```typescript
// /iam/src/views/Callback.vue
import { useRouter, useRoute } from 'vue-router';

const router = useRouter();
const route = useRoute();

onMounted(async () => {
  // 获取 redirect 参数
  const redirectPath = route.query.redirect as string;
  
  try {
    // 调用后端接口，完成 Token 交换
    const response = await fetch('/iam/api/v1/auth/sso/callback', {
      method: 'POST',
      credentials: 'include' // 携带 Cookie
    });
    
    const result = await response.json();
    
    if (result.code === 200) {
      // 成功，重定向回原始页面
      router.push(redirectPath || '/');
    } else {
      // 失败，跳转到登录页
      router.push('/login');
    }
  } catch (error) {
    console.error('SSO 回调失败:', error);
    router.push('/login');
  }
});
```

#### Step 11-13: AM 后端处理

```java
@PostMapping("/sso/callback")
@LoginIgnore
public RR ssoCallback(HttpServletRequest request) {
    // 1. 从 Cookie 中获取 SSO Token
    SSOToken ssoToken = SSOHelper.getSSOToken(request);
    
    if (ssoToken == null) {
        return R.fail("SSO Token 不存在");
    }
    
    // 2. 获取用户 ID
    String userId = ssoToken.getId();
    log.info("SSO 登录成功，用户ID: {}", userId);
    
    // 3. Kisso 会自动将 AM Token 写入 Cookie
    // （通过 SSOHelper.setSSOToken 或拦截器自动处理）
    
    // 4. 可选：缓存用户信息
    Set<Include> includes = EnumSet.of(
            Include.ROLES,
            Include.ACCOUNT,
            Include.PERMISSIONS
    );
    UserProfileDTO profile = userProfileAppService.getUserProfile(
        Long.valueOf(userId), includes, true
    );
    
    return R.ok(profile);
}
```

#### Step 14-16: 前端重定向并访问 API

- AM 前端收到成功响应
- 重定向到 `/iam/dashboard?id=123`
- 后续请求携带 AM Token Cookie
- 正常访问 API

---

### URL 编码说明

**为什么要多次编码？**

1. **第一次编码** (`encodeURIComponent(originalPath)`):
   - `/dashboard?id=123` → `%2Fdashboard%3Fid%3D123`
   - 目的：确保路径中的特殊字符（`/`, `?`, `=`）不会破坏 URL 结构

2. **第二次编码** (`encodeURIComponent(redirectUri)`):
   - `http://.../callback?redirect=%2Fdashboard...` → `http%3A%2F%2F...%2Fcallback%3Fredirect%3D%252Fdashboard...`
   - 目的：确保整个回调 URL 作为参数传递时不会被解析

**解码过程**:
- SSO 接收到 `redirect_uri` 后，会自动解码一次
- AM 后端接收到 `redirect` 参数时，Servlet 会自动解码一次
- 最终得到原始路径：`/dashboard?id=123`

---

---

## 🔧 后端实现

### 1. SSO 回调接口

**接口**: `POST /iam/api/v1/auth/sso/callback`

**功能**:
- 从 SSO Cookie 中读取 SSO Token
- 验证 Token 有效性
- Kisso 自动生成 AM Token 并写入 Cookie
- 返回用户详细信息

**代码位置**: `AuthController.java`

```java
@LoginIgnore
@PostMapping("/sso/callback")
public RR ssoCallback(HttpServletRequest request, HttpServletResponse response) {
    // 1. 从 SSO Cookie 中获取 SSO Token
    SSOToken ssoToken = SSOHelper.getSSOToken(request);
    
    if (ssoToken == null) {
        log.warn("SSO Token 不存在");
        return R.fail("SSO Token 不存在，请重新登录");
    }

    // 2. 获取用户 ID
    String userId = ssoToken.getId();
    log.info("SSO 登录成功，用户ID: {}", userId);

    // 3. Kisso 自动将 AM Token 写入 Cookie
    SSOHelper.setCookie(request, response, ssoToken, true);

    // 4. 获取用户详细信息
    Set<Include> includes = EnumSet.of(
            Include.ROLES,
            Include.ACCOUNT,
            Include.PERMISSIONS
    );
    UserProfileDTO profile = userProfileAppService.getUserProfile(
        Long.valueOf(userId), includes, true
    );
    
    // 5. 可选：缓存用户信息到 Redis
//    String cacheKey = "am:user:" + userId;
//    redisUtil.set(cacheKey, profile, 86400); // 24小时过期
//    log.info("用户信息已缓存到 Redis: {}", cacheKey);

    log.info("SSO 登录回调完成，用户: {}", userId);
    return R.ok(profile);
}
```

**响应示例**:

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "id": 1,
    "name": "admin",
    "account": {
      "account": "admin",
      "phone": "13800138000"
    },
    "roles": [
      {
        "id": 1,
        "name": "超级管理员",
        "code": "admin"
      }
    ],
    "permissions": [
      "system:user:view",
      "system:user:edit"
    ]
  }
}
```

### 2. 检查登录状态接口

**接口**: `GET /api/v1/auth/check-login`

**功能**: 前端判断用户是否已登录

**响应示例**:

**已登录**:
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "loggedIn": true,
    "userId": "1",
    "username": "admin"
  }
}
```

**未登录**:
```json
{
  "code": 200,
  "message": "success",
  "data": {
    "loggedIn": false
  }
}
```

---

## 🎨 前端集成

### AM 前端 Callback 页面

首先需要创建 Callback 页面，处理 SSO 重定向后的 Token 交换：

#### Vue 3 示例

```vue
<!-- /iam/src/views/Callback.vue -->
<template>
  <div class="callback-page">
    <p>正在登录...</p>
  </div>
</template>

<script setup lang="ts">
import { onMounted } from 'vue';
import { useRouter, useRoute } from 'vue-router';

const router = useRouter();
const route = useRoute();

onMounted(async () => {
  // 获取 redirect 参数
  const redirectPath = route.query.redirect as string;
  
  try {
    // 调用后端接口，完成 Token 交换
    const response = await fetch('/iam/api/v1/auth/sso/callback', {
      method: 'POST',
      credentials: 'include' // 携带 Cookie
    });
    
    const result = await response.json();
    
    if (result.code === 200) {
      console.log('SSO 登录成功', result.data);
      // 成功，重定向回原始页面
      router.push(redirectPath || '/am');
    } else {
      console.error('SSO 登录失败:', result.message);
      // 失败，跳转到登录页
      router.push('/iam/login');
    }
  } catch (error) {
    console.error('SSO 回调异常:', error);
    router.push('/iam/login');
  }
});
</script>

<style scoped>
.callback-page {
  display: flex;
  justify-content: center;
  align-items: center;
  height: 100vh;
  font-size: 18px;
}
</style>
```

#### React 示例

```tsx
// /iam/src/pages/Callback.tsx
import { useEffect } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';

export default function Callback() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();

  useEffect(() => {
    const handleCallback = async () => {
      const redirectPath = searchParams.get('redirect') || '/am';
      
      try {
        const response = await fetch('/iam/api/v1/auth/sso/callback', {
          method: 'POST',
          credentials: 'include'
        });
        
        const result = await response.json();
        
        if (result.code === 200) {
          console.log('SSO 登录成功', result.data);
          navigate(redirectPath);
        } else {
          console.error('SSO 登录失败:', result.message);
          navigate('/iam/login');
        }
      } catch (error) {
        console.error('SSO 回调异常:', error);
        navigate('/iam/login');
      }
    };

    handleCallback();
  }, [navigate, searchParams]);

  return <div>正在登录...</div>;
}
```

---

### 方式 1: Vue 3 完整示例

#### Step 1: 创建认证工具类

```typescript
// src/utils/auth.ts

/**
 * 检查用户是否已登录
 */
export async function checkLogin(): Promise<boolean> {
  try {
    const response = await fetch('/api/v1/auth/check-login');
    const result = await response.json();
    
    if (result.code === 200) {
      return result.data.loggedIn;
    }
    
    return false;
  } catch (error) {
    console.error('检查登录状态失败', error);
    return false;
  }
}

/**
 * 跳转到 SSO 登录页
 * @param originalPath 原始访问路径，登录后会重定向回这个路径
 */
export function redirectToSSOLogin(originalPath?: string) {
  // 1. 获取当前页面路径（如果没有传入）
  const path = originalPath || window.location.pathname + window.location.search;
  
  // 2. AM 前端回调地址
  const amCallbackUrl = 'https://example.com/iam/callback';
  
  // 3. 构造 recover 参数
  // 格式: amCallbackUrl?redirect=originalPath
  const recoverValue = `${amCallbackUrl}?redirect=${encodeURIComponent(path)}`;
  
  // 4. SSO 登录地址
  const ssoLoginUrl = `https://sso.example.com/login?recover=${encodeURIComponent(recoverValue)}`;
  
  console.log('跳转到 SSO 登录:', ssoLoginUrl);
  window.location.href = ssoLoginUrl;
}

/**
 * 登出
 */
export function logout() {
  // 清除本地存储
  localStorage.clear();
  sessionStorage.clear();
  
  // 跳转到 SSO 登出页
  window.location.href = 'http://localhost:8443/logout';
}
```

#### Step 2: 在路由守卫中使用

```typescript
// src/router/index.ts
import { createRouter, createWebHistory } from 'vue-router';
import { checkLogin, redirectToSSOLogin } from '@/utils/auth';

const router = createRouter({
  history: createWebHistory(),
  routes: [
    // ... 路由配置
  ]
});

// 全局前置守卫
router.beforeEach(async (to, from, next) => {
  // 检查是否需要登录
  const requiresAuth = to.meta.requiresAuth !== false;
  
  if (requiresAuth) {
    const isLoggedIn = await checkLogin();
    
    if (!isLoggedIn) {
      // 未登录，跳转到 SSO 登录页
      // 传入当前访问的路径，登录后会重定向回来
      redirectToSSOLogin(to.fullPath);
      return;
    }
  }
  
  next();
});

export default router;
```

#### Step 3: 在组件中使用

```vue
<!-- src/views/Home.vue -->
<template>
  <div>
    <h1>欢迎，{{ username }}</h1>
    <button @click="handleLogout">退出登录</button>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue';
import { logout } from '@/utils/auth';

const username = ref('');

onMounted(async () => {
  // 从 API 获取用户信息
  const response = await fetch('/api/v1/users/profile', {
    credentials: 'include' // 携带 Cookie
  });
  const result = await response.json();
  
  if (result.code === 200) {
    username.value = result.data.name;
  }
});

const handleLogout = () => {
  logout();
};
</script>
```

---

### 方式 2: React 示例

#### Step 1: 创建 Auth Context

```typescript
// src/context/AuthContext.tsx
import React, { createContext, useContext, useState, useEffect } from 'react';

interface AuthContextType {
  isLoggedIn: boolean;
  userId: string | null;
  username: string | null;
  login: () => void;
  logout: () => void;
}

const AuthContext = createContext<AuthContextType | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [isLoggedIn, setIsLoggedIn] = useState(false);
  const [userId, setUserId] = useState<string | null>(null);
  const [username, setUsername] = useState<string | null>(null);

  // 检查登录状态
  useEffect(() => {
    checkLoginStatus();
  }, []);

  const checkLoginStatus = async () => {
    try {
      const response = await fetch('/api/v1/auth/check-login', {
        credentials: 'include'
      });
      const result = await response.json();
      
      if (result.code === 200 && result.data.loggedIn) {
        setIsLoggedIn(true);
        setUserId(result.data.userId);
        setUsername(result.data.username);
      } else {
        setIsLoggedIn(false);
        setUserId(null);
        setUsername(null);
      }
    } catch (error) {
      console.error('检查登录状态失败', error);
    }
  };

  const login = (originalPath?: string) => {
    // 1. 获取当前页面路径
    const path = originalPath || window.location.pathname + window.location.search;
    
    // 2. AM 前端回调地址
    const amCallbackUrl = 'https://example.com/iam/callback';
    
    // 3. 构造 recover 参数
    const recoverValue = `${amCallbackUrl}?redirect=${encodeURIComponent(path)}`;
    
    // 4. SSO 登录地址
    const ssoLoginUrl = `https://sso.example.com/login?recover=${encodeURIComponent(recoverValue)}`;
    
    console.log('跳转到 SSO 登录:', ssoLoginUrl);
    window.location.href = ssoLoginUrl;
  };

  const logout = () => {
    localStorage.clear();
    sessionStorage.clear();
    window.location.href = 'http://localhost:8443/logout';
  };

  return (
    <AuthContext.Provider value={{ isLoggedIn, userId, username, login, logout }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within AuthProvider');
  }
  return context;
}
```

#### Step 2: 创建受保护路由

```typescript
// src/components/ProtectedRoute.tsx
import React from 'react';
import { Navigate } from 'react-router-dom';
import { useAuth } from '@/context/AuthContext';

interface ProtectedRouteProps {
  children: React.ReactNode;
}

export function ProtectedRoute({ children }: ProtectedRouteProps) {
  const { isLoggedIn } = useAuth();

  if (!isLoggedIn) {
    // 未登录，显示加载中或跳转到登录
    return <div>正在跳转登录...</div>;
  }

  return <>{children}</>;
}
```

#### Step 3: 在应用中使用

```tsx
// src/App.tsx
import React from 'react';
import { BrowserRouter, Routes, Route } from 'react-router-dom';
import { AuthProvider, useAuth } from './context/AuthContext';
import { ProtectedRoute } from './components/ProtectedRoute';
import Home from './views/Home';
import Login from './views/Login';

function App() {
  return (
    <AuthProvider>
      <BrowserRouter>
        <Routes>
          <Route path="/login" element={<Login />} />
          <Route
            path="/"
            element={
              <ProtectedRoute>
                <Home />
              </ProtectedRoute>
            }
          />
        </Routes>
      </BrowserRouter>
    </AuthProvider>
  );
}

export default App;
```

---

## ⚙️ 配置说明

### 后端配置 (application.yml)

```yaml
kisso:
  config:
    # Cookie 名称
    cookie-name: am_sso_token
    # Cookie 域名（跨域时需要设置）
    cookie-domain: localhost
    # Cookie 路径
    cookie-path: /
    # Cookie 有效期（秒）
    cookie-max-age: 86400
    # SameSite 策略
    cookie-same-site: Lax
    # 签名密钥
    sign-key: C691d971EJ3H376G81
    # 缓存有效期
    cache-expires: 86400
```

### 前端配置

**开发环境代理配置** (vite.config.ts):

```typescript
export default defineConfig({
  server: {
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        credentials: true // 允许携带 Cookie
      }
    }
  }
});
```

---

## 🔍 调试技巧

### 1. 检查 Cookie 是否写入

打开浏览器开发者工具 → Application → Cookies

应该看到:
- `am_sso_token` - AM 系统的 Token
- `sso_token` - SSO 系统的 Token（如果有）

### 2. 查看网络请求

打开 Network 面板，检查:
- 请求是否携带 Cookie
- 响应头是否包含 `Set-Cookie`

### 3. 后端日志

查看后端日志输出:
```
SSO 登录成功，用户ID: 1
用户信息已缓存到 Redis: am:user:1
SSO 登录回调完成，重定向到: http://localhost:3000/
```

---

## ❓ 常见问题

### Q1: Cookie 没有写入？

**检查项**:
1. 确认 `application.yml` 中的 `cookie-domain` 配置正确
2. 确认前后端域名一致或配置了 CORS
3. 检查浏览器是否阻止了第三方 Cookie

**解决方案**:
```yaml
kisso:
  config:
    cookie-domain: .example.com  # 使用父域名
    cookie-same-site: Lax        # 改为 Lax
```

### Q2: 跨域问题？

**解决方案**:

后端添加 CORS 配置:
```java
@Configuration
public class CorsConfig implements WebMvcConfigurer {
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOrigins("http://localhost:3000")
                .allowedMethods("*")
                .allowCredentials(true);
    }
}
```

前端请求携带 credentials:
```typescript
fetch('/api/v1/auth/check-login', {
  credentials: 'include'
});
```

### Q3: Token 过期如何处理？

**后端行为**：

当 Token 失效时，`LoginHandlerInterceptor` 会返回 401 状态码和 JSON 响应：

```json
{
  "code": 401,
  "message": "登录已过期，请重新登录",
  "data": null
}
```

**前端解决方案**：

#### **方案 1: Axios 拦截器（推荐）**

```typescript
// src/utils/http.ts
import axios from 'axios';
import { redirectToSSOLogin } from './auth';

const http = axios.create({
  baseURL: '/iam/api/v1',
  withCredentials: true // 携带 Cookie
});

// 响应拦截器
http.interceptors.response.use(
  response => response,
  error => {
    if (error.response?.status === 401) {
      // Token 过期，跳转到 SSO 登录
      console.warn('登录已过期，跳转到 SSO 登录');
      redirectToSSOLogin();
    }
    return Promise.reject(error);
  }
);

export default http;
```

#### **方案 2: Fetch API 封装**

```typescript
// src/utils/request.ts
import { redirectToSSOLogin } from './auth';

export async function request(url: string, options?: RequestInit) {
  const response = await fetch(`/iam/api/v1${url}`, {
    ...options,
    credentials: 'include' // 携带 Cookie
  });
  
  // 检查 401 状态码
  if (response.status === 401) {
    console.warn('登录已过期，跳转到 SSO 登录');
    redirectToSSOLogin();
    throw new Error('登录已过期');
  }
  
  if (!response.ok) {
    throw new Error(`HTTP error! status: ${response.status}`);
  }
  
  return response.json();
}

// 使用示例
const data = await request('/users/profile');
```

#### **方案 3: Vue Router 全局守卫**

```typescript
// src/router/index.ts
router.beforeEach(async (to, from, next) => {
  const requiresAuth = to.meta.requiresAuth !== false;
  
  if (requiresAuth) {
    try {
      // 尝试获取用户信息，如果 Token 失效会返回 401
      const response = await fetch('/iam/api/v1/auth/check-login', {
        credentials: 'include'
      });
      
      if (response.status === 401) {
        // Token 失效，跳转 SSO 登录
        redirectToSSOLogin(to.fullPath);
        return;
      }
      
      const result = await response.json();
      if (!result.data.loggedIn) {
        redirectToSSOLogin(to.fullPath);
        return;
      }
    } catch (error) {
      console.error('检查登录状态失败:', error);
      redirectToSSOLogin(to.fullPath);
      return;
    }
  }
  
  next();
});
```

---

## 🎯 最佳实践

1. **使用 HTTPS**: 生产环境务必使用 HTTPS，防止 Token 泄露
2. **设置合理的过期时间**: 根据安全需求调整 Token 有效期
3. **定期刷新 Token**: 对于长时间会话，考虑实现 Token 刷新机制
4. **清除敏感数据**: 登出时清除所有本地存储和 Cookie
5. **错误处理**: 完善的错误处理和用户提示

---

## 📞 技术支持

如有问题，请查看:
- Kisso SSO 官方文档: https://gitee.com/baomidou/kisso
- 项目 Issue: https://github.com/your-repo/issues

---

**祝您集成顺利！** 🚀
