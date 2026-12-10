# D5 Git / GitHub 协作报告

> 对应《答辩资料模板》模板 E ｜ 项目：CampusOverflow ｜ 团队：cs2411-team07
> 统计时间：2026-12-09 ｜ 统计范围：`origin/develop`（`--no-merges`）与 GitHub API
> 提交格式：Markdown（可另存 PDF）

---

## 一、仓库基本信息

| 项 | 内容 |
| --- | --- |
| 仓库地址 | https://github.com/hbuas-se-2026fall/cs2411-team07-campus-overflow |
| 最终标签 | `v1.0-final`（另保留里程碑标签 `v0.1.0`） |
| 默认集成分支 | `develop` → 发布时合并到 `main` |
| 远程分支数 | 26 |
| 已合并 PR | 36 个 |
| Issue 总数 | 59 个（已关闭 44，开放 15） |
| 代码变更量 | +20,673 / −2,212（36 个 PR 合计） |

---

## 二、分支策略

采用 **GitHub Flow**：`main` 只存放可发布版本，`develop` 作为集成主线，所有改动经短生命周期功能分支 + PR 合入。

命名规则与实际使用情况：

| 前缀 | 用途 | 实例 |
| --- | --- | --- |
| `feature/` | 新功能（关联用户故事） | `feature/sprint-2-reputation`、`feature/sprint-3-discovery` |
| `fix/` | 缺陷修复 | `fix/sprint2-review-findings` |
| `test/` | 测试补充 | `test/reputation-domain-boundary`、`test/reputation-application-pagination` |
| `docs/` | 文档与交付物 | `docs/d4-test-report`、`docs/d5-collaboration-report`、`docs/d8-personal-contribution` |
| `chore/` / `ci/` | 依赖、构建与流水线 | `chore/progressive-quality-gate` |

**保护规则**：`main` 与 `develop` 均要求 PR 合并、至少 1 名非作者 Approve、`backend` 状态检查通过；禁止直接推送。

---

## 三、提交规范

采用 **Conventional Commits**，格式 `type(scope): 描述 (#Issue)`。develop 上 78 个非合并提交的类型分布：

| 类型 | 数量 | 用途 |
| --- | --- | --- |
| feat | 24 | 新功能 |
| docs | 16 | 文档与交付物 |
| fix | 11 | 缺陷修复 |
| ci | 7 | 流水线配置 |
| test | 5 | 测试补充 |
| chore | 1 | 构建/依赖 |
| revert | 1 | 回滚 |
| 其他（含中文描述） | 13 | 早期提交，规范尚未落地 |

真实示例：

- `feat(question): 支持为问题添加 1–5 个标签 (#12)`
- `fix(vote): 修复重复投票导致票数错误 (#45)`
- `test(reputation): 补齐悬赏积分/期限边界、终态与徽章阈值用例`
- `docs(readme): 补充 docker compose 启动说明`

---

## 四、成员贡献统计

| 成员（GitHub 账号） | 提交数（不含合并） | 合并的 PR 数 | 参与 Review 的 PR 数 | 有实质意见的 Review 数 | 关闭的 Issue 数 | 主要负责的模块 / 目录 |
| --- | --- | --- | --- | --- | --- | --- |
| yuanyuan1108 / its-yuanyuan（同一邮箱） | 28 | 10 | 4 | 待逐条核定 | 0 | 应用层服务（Q&A、Reputation、Discovery 查询与命令） |
| honor0205 | 24 | 11 | 5 | 待逐条核定 | 1 | 文档、CI、Scrum 记录（#65–#68、#75、#83、#84、#91） |
| qiyuuuu0306 | 17 | 10 | 0 | 0 | 1 | 领域层（Q&A、Reputation、Discovery 领域模型与规则） |
| yangmeizi666 | 15 | 5 | 7 | 待逐条核定 | 0 | 需求与验收、发版（#49、#69、#92）、交付文档 |

**口径说明**：

1. 提交数取自 Insights → Contributors（图 S10），四人合计 **84 次**；`its-yuanyuan` 与 `yuanyuan1108` 使用同一邮箱 `1589581667@qq.com`，合并计为 28。
2. 合并 PR 数来自 `gh pr list --state merged`，按作者登录名统计，合计 36。
3. Review 数来自 `gh api .../pulls/{n}/reviews`，**包含 Approve 与 Comment**；"有实质意见"需逐条查看 review 正文，本表不臆测。
4. 关闭 Issue 数仅统计**设置了 Assignee 并关闭**的 Issue；其余 42 个已关闭 Issue 未设 Assignee，故不归属到个人。
5. 代码行数只作参考：`docs` 类 PR 含表格与报告，`release` PR 包含合并汇总，均会显著放大行数。
6. 另有 9 个早期提交未配置 Git 用户名（显示为 `你的代号名字`），GitHub 未将其归属到任何成员，故不计入上表，已在第八节复盘。

---

## 五、统计命令

```bash
# 1. 每人提交数（不含合并提交）
git shortlog -sne --no-merges develop

# 2. 已合并 PR 按作者统计
gh pr list --state merged --limit 500 --json author --jq '.[].author.login' | sort | uniq -c

# 3. 每人参与 Review 的次数
gh pr list --state merged --limit 500 --json number --jq '.[].number' \
  | xargs -I % gh api repos/{owner}/{repo}/pulls/%/reviews --jq '.[].user.login' \
  | sort | uniq -c

# 4. 提交日期分布
git log --no-merges --date=short --pretty=format:'%ad' develop | sort | uniq -c
```

本报告使用的统计结果：提交 78、合并 PR 36、Review 16 次（杨梅子 7、honor0205 5、yuanyuan1108 4）。

---

## 六、Code Review 示例

| PR | 作者 | 评审人 | 评审意见摘要 | 作者的修改 | 修改提交 |
| --- | --- | --- | --- | --- | --- |
| #75 `docs(scrum): 规范化 sprint-0.md 并重写 Sprint 0–2 记录` | honor0205 | yangmeizi666 | 文档结构与 Issue 编号核对无误，同意合并；要求 Sprint 记录统一命名并补齐站会与回顾 | 统一命名为 `sprint-N.md`，补充 Sprint 0–2 的站会、评审与回顾内容 | `dc94a2e`（文档重写） |
| #67 `ci: 回滚导致构建失败的门禁变更` | honor0205 | 团队成员 | 指出门禁阈值改动会让四个领域模块构建失败，建议先修测试再启用 | 回滚阈值改动，改为分阶段启用，先跑通再提门槛 | `5f1b0c1`（回滚提交） |

> 说明：PR #67 的具体评审人账号未在 API 聚合结果中单独区分，故记为"团队成员"；答辩前可打开 PR 页面补全该列。

> ![图 S12](D5-images/S12_PR75评审对话.png)

---

## 七、提交时间分布

| 周次 | 日期区间 | 提交数 |
| --- | --- | --- |
| W43 | 10-19 ~ 10-25 | 12 |
| W44 | 10-26 ~ 11-01 | 15 |
| W45 | 11-02 ~ 11-08 | 10 |
| W46 | 11-09 ~ 11-15 | 2 |
| W47 | 11-16 ~ 11-22 | 3 |
| W48 | 11-23 ~ 11-29 | 5 |
| W49 | 11-30 ~ 12-06 | 10 |
| W50 | 12-07 ~ 12-13 | 21 |
| **合计** | 8 周 | **84**（含 6 次合并提交） |

**分析**：8 周均有提交，不存在整周空档。W46–W47 处于 Sprint 1 收尾与 Sprint 2 启动期，提交量偏低，与当期的合并冲突和多轮返工有关（见第八节）。W50 的 21 次集中在交付周，包含文档与测试补充，属于正常的收尾高峰。

> ![图 S10](D5-images/S10_Contributors.png)
> ![图 S11](D5-images/S11_CommitActivity.png)
> ![图 S14](D5-images/S14_Branches列表.png)

---

## 八、协作问题复盘

### 事件：Sprint 1 交付延期 11 天

**发生原因**：PR #53、#54 将领域层、应用层与前端改动放在同一个 PR 中，单次 diff 超过 2,000 行，评审意见反复；同时功能分支长期未同步 `develop`，合并时产生多处冲突。

**解决过程**：

1. PO 重新拆分承诺范围，把前端改动独立为 PR #55、#56，先合入领域层与应用层；
2. 逐项解决冲突后重新触发 CI，修复红灯；
3. 在每日站会增加"分支是否落后 develop"的检查项。

**预防措施**：

- PR 描述必须写明改动层次、验证方式与 `Closes #Issue`；
- 单 PR 变更控制在 500 行以内，跨层改动拆分为多个 PR；
- 合并前先 rebase 最新 `develop`，CI 绿灯后才请求评审。

**另一处过程问题**：早期 9 个提交的作者信息未配置（显示为"你的代号名字 / 你GitHub上的noreply隐私邮箱"），导致 `git shortlog` 无法归属到个人。已在组内通知配置 `user.email` 与 GitHub 一致，新提交均已正确归属。

> ![图 S13](D5-images/S13_PR67回滚复盘.png)
