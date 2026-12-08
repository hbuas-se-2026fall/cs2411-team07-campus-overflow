# 测试与覆盖率报告

本目录存放测试报告（D4）所需的原始数据：覆盖率报告、测试统计、CI 运行记录截图。

## 目录约定

| 位置 | 内容 |
| --- | --- |
| `coverage/` | `mvn verify` 生成的 JaCoCo 报告（`backend/*/target/site/jacoco/` 的拷贝或截图） |
| `ci/` | GitHub Actions 最近 20 次运行的截图 |
| `e2e/` | 端到端测试运行截图或报告 |

## 报告必填内容（对应模板 D）

1. 测试策略与工具（单元 / 集成 / 端到端三个层次的工具清单）
2. 测试概况：用例数、通过率、行覆盖率、分支覆盖率
3. 按模块统计的覆盖率表（各模块行/分支覆盖率）
4. 代表性单元测试用例（注明测试设计方法）
5. 集成测试用例（说明数据隔离方式：事务回滚或 Testcontainers 重建）
6. 端到端用户旅程（含 flaky 用例的原因与处理）
7. 缺陷统计（致命/严重/一般/轻微，发现数、已修复、遗留、典型 Issue 编号）
8. 持续集成：workflow 文件路径、触发条件、最近 20 次运行通过率
9. 结论：总体质量评估与未被测试覆盖的风险点

## 覆盖率排除规则

覆盖率只统计团队新增代码。教师提供的 Identity 初始实现须在 JaCoCo 中按包排除，并在报告中写明排除规则。

## 生成命令

```bash
# 后端单元测试 + 覆盖率
cd backend && mvn verify

# 仅架构测试
cd backend && mvn test -pl co-bootstrap -Dtest=ArchitectureTest

# 前端类型检查与构建
cd frontend && npm run typecheck && npm run build
```
