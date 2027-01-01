# 贡献指南

感谢你关注 IAM！欢迎通过 Issue 和 Pull Request 参与贡献。

## 提交 Issue

- 先搜索已有 Issue，避免重复。
- 写明环境（JDK / MySQL / Redis 版本）、复现步骤、期望结果与实际结果，附必要日志（**不要粘贴令牌、口令、真实用户数据**）。
- 安全漏洞请按 [SECURITY.md](./SECURITY.md) 私下报告。

## 提交 Pull Request

1. Fork 仓库，基于 `master` 创建分支。
2. 保持改动聚焦，不混入格式化无关变更。
3. 新增功能或修复请附带测试，确保 `mvn test` 通过。
4. 提交前运行 `bash scripts/check-conformance.sh .`。
5. 在 PR 描述中说明改动内容、关联 Issue 与验证方式。

## 编码约定

- 遵循现有包结构与代码风格（`common` 放公共 DTO / Feign 接口，`core` 放控制层、服务与基础设施）。
- 不写死口令与密钥，数据库连接、内部令牌统一走配置项与环境变量。
- 新增依赖请确认许可证兼容（MIT / Apache-2.0 等宽松协议）。

## 许可

提交贡献即表示你同意以 [MIT License](./LICENSE) 授权你的贡献。
