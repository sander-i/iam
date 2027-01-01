# 平台资源管理接口优化说明

## 📋 优化概述

本次优化将分散在各个 Controller 中的平台关联接口统一整合到 **PlatformResourceController**，实现平台资源的集中管理。

---

## 🔄 接口变更对比

### ✅ 新增接口（推荐使用）

所有平台资源管理接口统一使用以下路径格式：
```
/platforms/{platformId}/resources/{resourceType}
```

#### 1. 用户资源管理
| 操作 | 新接口路径 | 请求方法 |
|------|-----------|---------|
| 关联单个用户 | `/platforms/{platformId}/resources/users` | POST |
| 批量关联用户 | `/platforms/{platformId}/resources/users/batch` | POST |
| 取消关联用户 | `/platforms/{platformId}/resources/users` | DELETE |
| 批量取消关联 | `/platforms/{platformId}/resources/users/batch` | DELETE |
| 查询关联用户 | `/platforms/{platformId}/resources/users` | GET |

#### 2. 角色资源管理
| 操作 | 新接口路径 | 请求方法 |
|------|-----------|---------|
| 关联单个角色 | `/platforms/{platformId}/resources/roles` | POST |
| 批量关联角色 | `/platforms/{platformId}/resources/roles/batch` | POST |
| 取消关联角色 | `/platforms/{platformId}/resources/roles` | DELETE |
| 批量取消关联 | `/platforms/{platformId}/resources/roles/batch` | DELETE |
| 查询关联角色 | `/platforms/{platformId}/resources/roles` | GET |

#### 3. 菜单资源管理
| 操作 | 新接口路径 | 请求方法 |
|------|-----------|---------|
| 关联单个菜单 | `/platforms/{platformId}/resources/menus` | POST |
| 批量关联菜单 | `/platforms/{platformId}/resources/menus/batch` | POST |
| 取消关联菜单 | `/platforms/{platformId}/resources/menus` | DELETE |
| 批量取消关联 | `/platforms/{platformId}/resources/menus/batch` | DELETE |
| 查询关联菜单 | `/platforms/{platformId}/resources/menus` | GET |

#### 4. 权限资源管理
| 操作 | 新接口路径 | 请求方法 |
|------|-----------|---------|
| 关联单个权限 | `/platforms/{platformId}/resources/permissions` | POST |
| 批量关联权限 | `/platforms/{platformId}/resources/permissions/batch` | POST |
| 取消关联权限 | `/platforms/{platformId}/resources/permissions` | DELETE |
| 批量取消关联 | `/platforms/{platformId}/resources/permissions/batch` | DELETE |
| 查询关联权限 | `/platforms/{platformId}/resources/permissions` | GET |

#### 5. 综合查询
| 操作 | 新接口路径 | 请求方法 |
|------|-----------|---------|
| 获取资源统计 | `/platforms/{platformId}/resources/summary` | GET |

---

### ❌ 已废弃接口（不再使用）

以下接口已从各 Controller 中移除：

#### UserController 移除的接口
- `POST /users/associate-platform` → 改用 `POST /platforms/{platformId}/resources/users`
- `POST /users/batch-associate-platform` → 改用 `POST /platforms/{platformId}/resources/users/batch`
- `POST /users/disassociate-platform` → 改用 `DELETE /platforms/{platformId}/resources/users`
- `POST /users/batch-disassociate-platform` → 改用 `DELETE /platforms/{platformId}/resources/users/batch`
- `GET /users/by-platform/{platformId}` → 改用 `GET /platforms/{platformId}/resources/users`

#### RoleController 移除的接口
- `POST /roles/associate-platform` → 改用 `POST /platforms/{platformId}/resources/roles`
- `POST /roles/batch-associate-platform` → 改用 `POST /platforms/{platformId}/resources/roles/batch`
- `POST /roles/disassociate-platform` → 改用 `DELETE /platforms/{platformId}/resources/roles`
- `POST /roles/batch-disassociate-platform` → 改用 `DELETE /platforms/{platformId}/resources/roles/batch`
- `GET /roles/by-platform/{platformId}` → 改用 `GET /platforms/{platformId}/resources/roles`

#### MenuController 移除的接口
- `POST /menus/associate-platform` → 改用 `POST /platforms/{platformId}/resources/menus`
- `POST /menus/batch-associate-platform` → 改用 `POST /platforms/{platformId}/resources/menus/batch`
- `POST /menus/disassociate-platform` → 改用 `DELETE /platforms/{platformId}/resources/menus`
- `POST /menus/batch-disassociate-platform` → 改用 `DELETE /platforms/{platformId}/resources/menus/batch`
- `GET /menus/by-platform/{platformId}` → 改用 `GET /platforms/{platformId}/resources/menus`

#### PermissionController 移除的接口
- `POST /permissions/associate-platform` → 改用 `POST /platforms/{platformId}/resources/permissions`
- `POST /permissions/batch-associate-platform` → 改用 `POST /platforms/{platformId}/resources/permissions/batch`
- `POST /permissions/disassociate-platform` → 改用 `DELETE /platforms/{platformId}/resources/permissions`
- `POST /permissions/batch-disassociate-platform` → 改用 `DELETE /platforms/{platformId}/resources/permissions/batch`
- `GET /permissions/by-platform/{platformId}` → 改用 `GET /platforms/{platformId}/resources/permissions`

---

## 💡 使用示例

### 示例 1：为平台配置完整资源

```javascript
const platformId = 1;

// 1. 批量关联用户
await fetch(`/platforms/${platformId}/resources/users/batch`, {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify([1, 2, 3])
});

// 2. 批量关联角色
await fetch(`/platforms/${platformId}/resources/roles/batch`, {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify([1, 2])
});

// 3. 批量关联菜单
await fetch(`/platforms/${platformId}/resources/menus/batch`, {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify([1, 2, 3, 4, 5])
});

// 4. 批量关联权限
await fetch(`/platforms/${platformId}/resources/permissions/batch`, {
  method: 'POST',
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify([10, 11, 12, 13])
});

// 5. 查看资源配置统计
const summary = await fetch(`/platforms/${platformId}/resources/summary`);
console.log(await summary.json());
// { platformId: 1, userCount: 3, roleCount: 2, menuCount: 5, permissionCount: 4 }
```

### 示例 2：前端页面调用

```vue
<template>
  <div class="platform-resource-manager">
    <!-- 用户管理 -->
    <el-tabs v-model="activeTab">
      <el-tab-pane label="用户管理" name="users">
        <user-resource-panel :platform-id="platformId" />
      </el-tab-pane>
      
      <!-- 角色管理 -->
      <el-tab-pane label="角色管理" name="roles">
        <role-resource-panel :platform-id="platformId" />
      </el-tab-pane>
      
      <!-- 菜单管理 -->
      <el-tab-pane label="菜单管理" name="menus">
        <menu-resource-panel :platform-id="platformId" />
      </el-tab-pane>
      
      <!-- 权限管理 -->
      <el-tab-pane label="权限管理" name="permissions">
        <permission-resource-panel :platform-id="platformId" />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup>
import { ref } from 'vue';

const platformId = ref(1);
const activeTab = ref('users');
</script>
```

---

## ✨ 优化优势

### 1. **统一的接口风格**
- 所有平台资源操作都遵循相同的路径模式
- 便于前端封装统一的 API 调用方法

### 2. **清晰的资源归属**
- 以平台为中心，直观展示平台拥有的资源
- 符合"平台维度权限隔离"的设计理念

### 3. **简化前端开发**
- 无需在不同 Controller 之间切换
- 统一的错误处理和响应格式

### 4. **更好的可维护性**
- 平台资源管理逻辑集中在一个 Controller
- 便于后续扩展新的资源类型

### 5. **RESTful 风格**
- 使用标准 HTTP 方法（GET/POST/DELETE）
- 路径清晰表达资源层级关系

---

## 📝 迁移建议

### 对于前端开发者
1. 更新 API 调用路径，使用新的统一接口
2. 可以封装统一的资源管理工具类
3. 利用新的 `summary` 接口快速展示平台资源概览

### 对于后端开发者
1. 旧的接口已完全移除，确保前端已完成迁移
2. PlatformAssociationService 保持不变，继续复用
3. 如需扩展新资源类型，只需在 PlatformResourceController 中添加对应接口

---

## 🔗 相关文档

- [API 文档](./API_DOCUMENTATION.md) - 完整的接口说明
- [多平台授权架构设计](./mysql-am.sql) - 数据库表结构设计

---

**更新时间**: 2026-05-04  
**版本**: v1.1
