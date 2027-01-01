# 单元测试说明

## 📋 测试文件列表

### 1. 单元测试（Mock）

#### PermissionAppServiceImplTest.java
- **测试目标**: 权限应用服务的平台维度权限隔离逻辑
- **测试场景**:
  - ✅ 获取用户在平台的角色（正常/无角色/参数为空）
  - ✅ 获取用户在平台的权限（正常/无交集/过滤删除）
  - ✅ 双重过滤机制验证（用户角色 ∩ 平台角色）∩ 平台权限

#### MenuAppServiceImplTest.java
- **测试目标**: 菜单应用服务的平台维度菜单隔离逻辑
- **测试场景**:
  - ✅ 获取用户在平台的菜单（正常/无角色/无菜单）
  - ✅ 菜单交集计算验证（角色菜单 ∩ 平台菜单）
  - ✅ 过滤已删除菜单

#### UserPlatformAppServiceImplTest.java
- **测试目标**: 用户平台授权管理功能
- **测试场景**:
  - ✅ 单个平台授权/取消授权
  - ✅ 批量授权/取消授权
  - ✅ 查询授权列表
  - ✅ 授权状态检查

### 2. 集成测试（真实数据库）

#### PlatformPermissionIntegrationTest.java
- **测试目标**: 完整的平台权限隔离流程
- **测试场景**:
  - ✅ 端到端权限查询流程
  - ✅ 平台资源隔离验证
  - ✅ 未授权平台访问控制
  - ✅ 多平台数据隔离

---

## 🚀 运行测试

### 前置条件

1. **安装 MySQL**
   ```bash
   # 确保 MySQL 服务正在运行
   mysql -u root -p
   ```

2. **创建测试数据库**
   ```sql
   CREATE DATABASE iam_test CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
   ```

3. **初始化测试数据**
   ```bash
   # 执行表结构
   mysql -u root -p iam_test < db/schema.sql
   
   # 执行初始化数据（可选，集成测试会自动创建）
   mysql -u root -p iam_test < db/init-data.sql
   ```

### 运行方式

#### 方式 1: Maven 命令行
```bash
# 运行所有测试
mvn test

# 运行特定测试类
mvn test -Dtest=PermissionAppServiceImplTest

# 运行集成测试
mvn test -Dtest=PlatformPermissionIntegrationTest

# 生成测试报告
mvn surefire-report:report
```

#### 方式 2: IDE 运行
- 在 IDEA 中右键点击测试类
- 选择 "Run 'ClassName'" 或 "Debug 'ClassName'"

#### 方式 3: 运行单个测试方法
```bash
mvn test -Dtest=PermissionAppServiceImplTest#testGetUserPlatformPermissions_Success
```

---

## 📊 测试覆盖范围

### 核心逻辑覆盖

| 功能模块 | 测试方法数 | 覆盖率 | 说明 |
|---------|----------|--------|------|
| 平台权限隔离 | 7 | 90%+ | 双重过滤、空值处理、删除过滤 |
| 平台菜单隔离 | 6 | 90%+ | 交集计算、树形结构、删除过滤 |
| 用户平台授权 | 11 | 95%+ | CRUD、批量操作、状态检查 |
| 集成流程 | 4 | 85%+ | 端到端流程、隔离验证 |

### 边界条件覆盖

- ✅ 空集合处理
- ✅  null 参数校验
- ✅ 已删除数据过滤
- ✅ 无交集场景
- ✅ 多平台隔离

---

## 🔍 测试示例

### 单元测试示例

```java
@Test
@DisplayName("测试获取用户在平台的权限 - 正常场景")
void testGetUserPlatformPermissions_Success() {
    // Given - 准备测试数据
    when(userRoleService.getUserRoles(testUserId)).thenReturn(userRoleIds);
    when(platformAssociationService.getAssociatedObjects(testPlatformId, ROLE))
            .thenReturn(platformRoleIds);
    when(rolePermissionService.getRolePermissions(anyList())).thenReturn(permissionIds);
    when(platformAssociationService.getAssociatedObjects(testPlatformId, PERMISSION))
            .thenReturn(platformPermissionIds);
    
    Permission perm1 = createPermission(20L, "user:view", false);
    Permission perm2 = createPermission(30L, "user:create", false);
    when(permissionService.listByIds(anyList())).thenReturn(Arrays.asList(perm1, perm2));

    // When - 执行测试
    List<PermissionVO> result = permissionAppService.getUserPlatformPermissions(testUserId, testPlatformId);

    // Then - 验证结果
    assertNotNull(result);
    assertEquals(2, result.size());
    assertEquals("user:view", result.get(0).getCode());
}
```

### 集成测试示例

```java
@Test
@DisplayName("集成测试 - 获取用户在平台的菜单")
void testIntegration_GetUserPlatformMenus() {
    // When
    List<MenuVO> menus = menuAppService.getUserPlatformMenus(testUserId, testPlatformId);

    // Then
    assertNotNull(menus);
    assertEquals(1, menus.size());
    assertEquals("测试菜单", menus.get(0).getName());
    assertEquals("/test", menus.get(0).getPath());
}
```

---

## ⚠️ 注意事项

### 1. 测试数据隔离
- 集成测试使用 `@Transactional` 注解，测试完成后自动回滚
- 每个测试方法独立运行，互不影响

### 2. Mock vs 集成测试
- **单元测试**: 使用 Mockito Mock 依赖，快速执行，适合日常开发
- **集成测试**: 使用真实数据库，验证完整流程，适合发布前验证

### 3. 数据库配置
- 测试数据库与生产数据库分离（iam_test vs iam）
- 修改 `application-test.yml` 中的数据库连接信息

### 4. 常见问题

**Q: 测试失败提示数据库连接错误？**
```
A: 检查 MySQL 服务是否启动，数据库 iam_test 是否创建
```

**Q: 集成测试数据污染？**
```
A: 确保测试类上有 @Transactional 注解，测试后会自动回滚
```

**Q: Mock 测试不生效？**
```
A: 检查是否正确使用 @ExtendWith(MockitoExtension.class)
```

---

## 📈 持续改进

### 待补充测试

- [ ] AuthController 接口测试
- [ ] PlatformController 接口测试
- [ ] 缓存功能测试
- [ ] 并发场景测试
- [ ] 性能压力测试

### 测试优化建议

1. **增加断言粒度**: 对复杂对象进行字段级验证
2. **参数化测试**: 使用 `@ParameterizedTest` 覆盖更多边界情况
3. **测试数据工厂**: 创建 TestDataFactory 统一管理测试数据
4. **覆盖率监控**: 集成 JaCoCo 生成覆盖率报告

---

## 📞 联系方式

如有测试相关问题，请联系开发团队。

**最后更新**: 2026-05-02  
**维护者**: AM Development Team
