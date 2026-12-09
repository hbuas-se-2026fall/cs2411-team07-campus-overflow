# D5 Git / GitHub 协作报告

> 对应《答辩资料模板》模板 E。统计时间：2026-12-09，统计范围：`origin/develop`（`--no-merges`）。
> 数据来源：`git shortlog`、`git log`、`gh pr list`、GitHub Actions 运行记录。完整清单见附录。

## 1. 仓库基本信息

| 项目 | 内容 |
| --- | --- |
| 仓库名称 | `cs2411-team07-campus-overflow` |
| 仓库地址 | https://github.com/hbuas-se-2026fall/cs2411-team07-campus-overflow |
| 创建时间 | 2026-10-26 |
| 默认分支 | `develop` |
| 团队规模 | 4 人 |
| 版本标签 | `v0.1.0`、`v0.2.0`、`v0.3.0`、`v1.0-final` |
| 累计 PR | 36 个（33 个已合并，3 个待评审） |
| 远程分支 | 22 个（含 `main`、`develop` 与 20 个功能/修复/文档分支） |

## 2. 分支策略

采用 GitHub Flow 的变体：`main` 只接受发布 PR，日常集成在 `develop`，功能开发使用短生命周期分支，合并后删除。

| 分支类型 | 命名规则 | 仓库中的真实示例 |
| --- | --- | --- |
| 功能分支 | `feature/<Issue或任务>-<描述>` | `feature/6-question-post-edit-accept`、`feature/9-answer-vote-comment-walking-skeleton`、`feature/qa-question-command-query-service` |
| 缺陷修复 | `fix/<描述>` | `fix/ci-arch-fix` |
| 测试补充 | `test/<范围>` | 通过 PR 分支 `test/notification-boundary`、`test/notification-projector-qa-events` |
| 文档 | `docs/<范围>` | `docs/sprint-records-rework`、`docs/d4-test-report`、`docs/d5-collaboration-report` |
| 发布 | `release/<版本>` | `release/v0.1.0`、`release/v0.3.0` |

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
| 其他（Sprint 记录、revert、merge 等） | 8 |

真实提交示例：

```
feat(qa): Answer Vote Comment应用服务 QaQueryApiImpl + S1前端 (#9 #11 #15 #17 #19)
feat(reputation): 悬赏结算/排行榜/声誉档案查询与应用层测试（PB-24/25/26/27/30）
test(discovery): 补齐回答采纳与教师认证事件的通知投影用例
fix(reputation,discovery): 补齐 S3 域行走骨架空桩，修正采纳校验顺序
```

## 4. 成员贡献统计

| GitHub 账号 | 非合并提交 | 已合并 PR | 说明 |
| --- | --- | --- | --- |
| `its-yuanyuan` / `yuanyuan1108` | 28 | 10 | 同一成员的两个提交标识（邮箱一致），涉及 Q&A、Reputation、Discovery 与前端 |
| `honor0205` | 21 | 10 | 流程与文档：Sprint 记录、CI 治理、Discovery 测试补充 |
| `qiyuuuu0306` | 17 | 10 | 领域层：采纳、声誉账户、通知投影与服务 |
| `yangmeizi666` | 3 | 3 | 产品负责人：三个发布 PR（v0.1.0、v0.3.0、v0.9.0），评审 5 个 PR |
| （未配置用户名） | 9 | 0 | 早期提交未配置 `user.name`，需规范 |

> 代码行数受格式化与锁文件影响，仅作参考；评审质量见第 6 节。

## 5. 统计命令

```bash
# 每人提交数（不含合并提交）
git shortlog -sne --no-merges origin/develop

# 已合并 PR 按作者统计
gh pr list --state merged --limit 500 --json author \
  --jq 'group_by(.author.login)|map({author:.[0].author.login,count:length})'

# 每人参与评审的次数
gh pr list --state merged --limit 500 --json number \
  --jq '.[].number' | xargs -I % gh api repos/{owner}/{repo}/pulls/%/reviews \
  --jq '.[].user.login' | sort | uniq -c

# 按周统计提交分布
git log --no-merges --date=format:'%Y-W%V' --pretty=format:'%ad' origin/develop | sort | uniq -c
```

## 6. Code Review 示例

**示例 1：PR #69（release: v0.3.0 Sprint 2 声誉里程碑）**

评审人 `yuanyuan1108` 的意见：

> 评审通过，同意合入 main 发布 v0.3.0。Sprint2 的声誉账户、徽章、悬赏、排行榜与前端四项交付齐全，事件幂等重放有单测覆盖，CI 已纳入 Reputation 模块质量门禁。Discovery 监听器空骨架已在描述中声明为 Sprint3 范围，可接受。合并后打 tag v0.3.0 即可。

处理结果：按意见合并并打标签 `v0.3.0`；Discovery 空骨架明确顺延至 Sprint 3，未被误认为已完成。

**示例 2：PR #75（docs: 规范化 sprint-0.md 文件名并重写 Sprint 0-2 记录）**

评审人 `yangmeizi666` 的意见：

> 文档结构与 Issue 编号核对无误，同意合并。

处理结果：合并，Sprint 记录统一为 `docs/scrum/sprint-N.md` 命名。

**示例 3：PR #67（revert: 恢复 ci.yml 的 SPRINT_MODULES 至 Sprint 1 版本）**

这是一次由 CI 门禁误伤触发的回滚：Sprint 2 扩展模块后流水线变红，团队选择先回滚再小步重加，评审通过后当天合入。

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

**事件一：Sprint 1 延期 11 天**

- **原因**：PR #53、#54 涉及 Q&A 应用层与前端联调，评审意见反复，单次评审周期超过 3 天；开发分支长期未同步 `develop`，产生合并冲突。
- **解决**：拆分 PR 粒度，先合并领域层与应用层，前端改动单独提 PR；每日站会同步分支状态。
- **预防**：功能分支生命周期控制在 3 天内；提交前 `git pull --rebase origin develop`；PR 描述必须写清改动范围与验证方式。

**事件二：CI 门禁扩展导致流水线变红**

- **原因**：Sprint 2 把 Reputation 模块加入 `SPRINT_MODULES` 后，覆盖率与架构规则未同步调整，CI 直接失败。
- **解决**：PR #67 先回滚到 Sprint 1 版本恢复绿色，再由 PR #68 小步重新加入并跑通。
- **预防**：扩展质量门禁前先在本地跑通全量 `mvn verify`，并在 PR 描述中附本地执行结果。

## 9. 结论

团队已形成“Issue → 功能分支 → PR → 评审 → 合并 → 打标签”的完整闭环：8 周持续提交、33 个 PR 合并、5 个版本标签、CI 保持绿色。主要不足是评审意见深度不够、部分提交未配置规范用户名，已在改进方向中列明。

## 附录 A　全部 Pull Request 清单（36 个）

| # | 状态 | 作者 | 标题 |
| --- | --- | --- | --- |
| 48 | MERGED | yuanyuan1108 | docs(readme): 增加开发者须知，补充管理员/教师账号获取说明 |
| 49 | MERGED | yangmeizi666 | release: Sprint 0 发布 v0.1.0 |
| 51 | MERGED | qiyuuuu0306 | feat: 实现Question.accept采纳答案领域方法 |
| 52 | MERGED | yuanyuan1108 | Feature/9 answer vote comment walking skeleton |
| 53 | MERGED | yuanyuan1108 | feat(qa): Answer Vote Comment应用服务 QaQueryApiImpl + S1前端 (#9 #11 #15 #17 #19) |
| 54 | MERGED | qiyuuuu0306 | feat: 实现采纳回答 AcceptAnswer command handler |
| 55 | MERGED | yuanyuan1108 | feat(qa): 实现问题命令/查询应用服务，修复 PR#54 编译错误与 demo 启动失败 |
| 56 | MERGED | yuanyuan1108 | docs(qa): 添加 qa.http 冒烟演示脚本，覆盖问答闭环全链路 (#19) |
| 57 | MERGED | honor0205 | chore(release): release v0.2.0 Sprint1问答核心完成 |
| 58 | MERGED | qiyuuuu0306 | feat: 新增信誉积分账号规则模块 |
| 59 | MERGED | qiyuuuu0306 | feat: 实现 ReputationAccountService 积分账户服务 |
| 60 | MERGED | qiyuuuu0306 | feat: 新增声誉账户对账功能 |
| 61 | MERGED | honor0205 | Feature/wiki backup |
| 63 | MERGED | yuanyuan1108 | feat(reputation): 悬赏结算/排行榜/声誉档案查询与应用层测试（PB-24/25/26/27/30） |
| 64 | MERGED | yuanyuan1108 | feat(reputation-ui): 声誉档案页/流水分页与问题悬赏面板（PB-29） |
| 65 | MERGED | honor0205 | docs(scrum): complete sprint‑0 standup & retrospective content |
| 66 | MERGED | honor0205 | docs(scrum): complete sprint-1 standup & retrospective content |
| 67 | MERGED | honor0205 | revert: 恢复ci.yml的SPRINT_MODULES至Sprint1版本 |
| 68 | MERGED | honor0205 | ci: update sprint‑2 module scope for progressive quality gate (#63) |
| 69 | MERGED | yangmeizi666 | release: v0.3.0 sprint‑2 reputation milestone |
| 71 | MERGED | qiyuuuu0306 | T3-03：实现 MentionParser 和 Notification 领域方法 |
| 72 | MERGED | qiyuuuu0306 | feat:实现通知投影器 NotificationProjector（T3-06） |
| 73 | MERGED | qiyuuuu0306 | feat: 实现通知业务服务 NotificationService（T3-07） |
| 74 | MERGED | qiyuuuu0306 | 新增通知应用层单元测试 DiscoveryApplicationTest（T3-08） |
| 75 | MERGED | honor0205 | docs(scrum): 规范化 sprint-0.md 文件名并重写 Sprint 0-2 记录 |
| 76 | MERGED | qiyuuuu0306 | feat: 补完通知投影的 @提及通知与跳转链接（T3-06 补充） |
| 80 | MERGED | yuanyuan1108 | feat: 实现搜索发现核心（T3-01/02/04/05 + T3-08 半） |
| 81 | MERGED | yuanyuan1108 | fix: 补齐声誉链路并修复启动与前端演示阻塞 |
| 82 | MERGED | yuanyuan1108 | feat(frontend): Sprint4 前端体验打磨与 Discovery 回归 |
| 83 | MERGED | honor0205 | test(discovery): 补齐 Notification 标题截断与已读幂等边界用例 |
| 84 | MERGED | honor0205 | test(discovery): 补齐回答采纳与教师认证事件的通知投影用例 |
| 86 | OPEN | yangmeizi666 | docs(readme): 更新为团队交付版，补充一键部署与测试账号 |
| 88 | OPEN | yangmeizi666 | docs(defense): 提交 D4 测试报告 |
| 90 | OPEN | yangmeizi666 | docs(defense): 提交 D5 Git 协作报告 |
| 91 | MERGED | honor0205 | docs(scrum): 修正开发者A/B标注错位，与仓库实际分工对齐 |
| 92 | MERGED | yangmeizi666 | release:Sprint3 RC v0.9.0 |

## 附录 B　远程分支清单

| 分支 |
| --- |
| origin/dev-qiyuuuu0306 |
| origin/dev-restore-ask-auth |
| origin/develop |
| origin/docs/d4-test-report |
| origin/docs/d5-collaboration-report |
| origin/docs/readme-team-handbook |
| origin/feature/19-qa-smoke-script |
| origin/feature/6-question-post-edit-accept |
| origin/feature/9-answer-vote-comment-walking-skeleton |
| origin/feature/9‑11‑15‑17‑19‑answer‑vote‑comment‑api‑frontend |
| origin/feature/add-story-template |
| origin/feature/co-qa-command-accept-answer |
| origin/feature/honor0205-hello |
| origin/feature/qa-question-command-query-service |
| origin/feature/sprint0-team-agreement |
| origin/feature/t0-env-run |
| origin/feature/t0-sprint-backlog |
| origin/feature/t011-readme-dev-note |
| origin/feature/yuanyuan1108-intro |
| origin/fix/ci-arch-fix |
| origin/main |
