# D5 Git / GitHub 协作报告

> 对应《答辩资料模板》模板 E。统计时间：2026-12-08，统计范围：`origin/develop`（`--no-merges`）。

## 1. 仓库基本信息

| 项目 | 内容 |
| --- | --- |
| 仓库名称 | `cs2411-team07-campus-overflow` |
| 仓库地址 | https://github.com/hbuas-se-2026fall/cs2411-team07-campus-overflow |
| 创建时间 | 2026-10-26 |
| 默认分支 | `develop` |
| 团队规模 | 4 人 |
| 版本标签 | `v0.1.0`、`v0.2.0`（v0.2.0）、`v0.3.0`、`v1.0-final` |

## 2. 分支策略

采用 GitHub Flow 的变体：`main` 只接受发布 PR，日常集成在 `develop`，功能开发使用短生命周期分支，合并后删除。

| 分支类型 | 命名规则 | 实际示例 |
| --- | --- | --- |
| 功能分支 | `feature/<模块或Issue>-<描述>` | `feature/t3-discovery-core`、`feature/s4-frontend-polish` |
| 缺陷修复 | `fix/<描述>` | `fix/ci-arch-fix` |
| 测试补充 | `test/<范围>` | `test/notification-boundary`、`test/notification-projector-qa-events` |
| 文档 | `docs/<范围>` | `docs/sprint-records-rework` |

分支保护：`main` 与 `develop` 要求 PR 合并、CI 通过、至少一名非作者 Approve。

## 3. 提交规范

采用 Conventional Commits，提交信息关联 Issue 编号（`(#编号)` 或 PR 描述中的 `Closes #编号`）。

提交类型分布（`origin/develop`，非合并提交）：

| 类型 | 数量 |
| --- | --- |
| feat | 24 |
| docs | 16 |
| fix | 11 |
| ci | 7 |
| test | 5 |
| 其他（Sprint 记录、merge 等） | 8 |

真实示例：

```
feat(qa): 实现问题命令/查询应用服务，补齐Tags与采纳领域规则 (#53)
fix(reputation,discovery): 补齐 S3 域行走骨架空桩，修正采纳校验顺序
test(discovery): 补齐回答采纳与教师认证事件的通知投影用例
docs(scrum): 规范化 sprint-0.md 文件名并重写 Sprint 0-2 记录
```

## 4. 成员贡献统计

| GitHub 账号 | 提交数（非合并） | 已合并 PR | 说明 |
| --- | --- | --- | --- |
| `its-yuanyuan` / `yuanyuan1108` | 27 + 1 | 10 | 同一成员的两个提交标识（邮箱相同），建议统一 Git 用户配置 |
| `honor0205` | 21 | 9 | — |
| `qiyuuuu0306` | 17 | 10 | — |
| （未配置用户名） | 9 | — | 早期提交未配置 `user.name`，显示为占位名，需后续规范 |
| `yangmeizi666` | 3 | 2 | 产品负责人：含 v0.1.0、v0.3.0 两个发布 PR，评审 5 个 PR |

> 代码行数受格式化与依赖文件影响，仅作参考。评审次数与 PR 质量见第 6 节。

## 5. 统计命令

```bash
# 每人提交数（不含合并提交）
git shortlog -sne --no-merges origin/develop

# 已合并 PR 按作者统计
gh pr list --state merged --limit 500 --json author \
  --jq 'group_by(.author.login)|map({author:.[0].author.login,count:length})'

# 每人提交的 Review 次数
gh pr list --state merged --limit 500 --json number \
  --jq '.[].number' | xargs -I % gh api repos/{owner}/{repo}/pulls/%/reviews \
  --jq '.[].user.login' | sort | uniq -c

# 按日期统计提交分布
git log --no-merges --date=format:'%Y-W%V' --pretty=format:'%ad' origin/develop | sort | uniq -c
```

## 6. Code Review 示例

**示例 1：PR #69（release: v0.3.0 Sprint 2 声誉里程碑）**

评审人 `yuanyuan1108` 的意见：

> 评审通过，同意合入 main 发布 v0.3.0。Sprint2 的声誉账户、徽章、悬赏、排行榜与前端四项交付齐全，事件幂等重放有单测覆盖，CI 已纳入 Reputation 模块质量门禁。Discovery 监听器空骨架已在描述中声明为 Sprint3 范围，可接受。合并后打 tag v0.3.0 即可。

处理结果：按意见合并并打标签 `v0.3.0`，Discovery 空骨架顺延至 Sprint 3。

**示例 2：PR #75（docs: 规范化 sprint-0.md 文件名并重写 Sprint 0-2 记录）**

评审人 `yangmeizi666` 的意见：

> 文档结构与 Issue 编号核对无误，同意合并。

处理结果：合并，Sprint 记录统一为 `docs/scrum/sprint-N.md` 命名。

**改进方向**：部分评审以 Approve + 简要意见为主，未指出具体代码问题。后续要求每条评审至少提出一个可执行意见（边界条件、命名、测试缺口）。

## 7. 提交时间分布

按 ISO 周统计（`origin/develop`）：

| 周次 | 提交数 | 阶段 |
| --- | --- | --- |
| 2026-W43 | 12 | Sprint 0 启动 |
| 2026-W44 | 15 | Sprint 0–1 |
| 2026-W45 | 10 | Sprint 1 |
| 2026-W46 | 2 | 考试周空档 |
| 2026-W47 | 3 | Sprint 1 收尾 |
| 2026-W48 | 5 | Sprint 2 启动 |
| 2026-W49 | 10 | Sprint 2 |
| 2026-W50 | 20 | Sprint 2 收尾与答辩准备 |

结论：8 周均有提交，不存在“最后一晚一次性提交”；W46–W47 因校内考试出现空档，已在 Sprint 1 记录中说明并顺延收尾。

## 8. 协作问题复盘

**事件**：Sprint 1 原计划 2026-11-02 至 11-15 完成，实际于 11-26 收尾，推迟 11 天。

- **原因**：PR #53、#54 涉及 Q&A 应用层与前端联调，评审意见反复，单次评审周期超过 3 天；同时开发分支长期未同步 `develop`，产生合并冲突。
- **解决**：拆分 PR 粒度，先合并领域层与应用层，前端改动单独提 PR；每日站会同步分支状态，冲突在 30 分钟内由提交者认领处理。
- **预防**：功能分支生命周期控制在 3 天内；提交前先 `git pull --rebase origin develop`；PR 描述必须写清改动范围与验证方式。

## 9. 结论

团队已形成“Issue → 功能分支 → PR → 评审 → 合并 → 打标签”的完整闭环，8 周持续提交、29 个 PR 合并、CI 保持绿色。主要不足是评审意见深度不够、部分提交未配置规范用户名，已在改进方向中列明。
