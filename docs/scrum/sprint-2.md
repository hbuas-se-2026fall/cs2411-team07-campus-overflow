# Sprint 2（第4‑5周）

## Sprint Goal
问答行为能够异步、幂等地转化为声誉、徽章、悬赏与排行榜：采纳后回答者声誉+15，悬赏可以发起、结算与到期退款，排行榜按周/月/学期展示，对账结果一致。

## 计划：纳入的 PBI 与故事点

| PBI | 标题 | 负责人 | SP | 优先级 |
|---|---|---|---|---|
| PB-20 | 声誉账户与规则手册（ReputationRulebook / ReputationAccount） | 开发者A | 5 | must |
| PB-21 | 声誉事件处理器（注册/采纳/投票/作答/背书） | 开发者A | 8 | must |
| PB-22 | 声誉账本与对账服务 ReconciliationService | 开发者A | 5 | must |
| PB-23 | 声誉查询接口与越权校验 | 开发者A | 3 | must |
| PB-24 | 悬赏领域模型（open / award / close / isDue） | 开发者B | 5 | must |
| PB-25 | 悬赏服务与到期退款 | 开发者B | 5 | must |
| PB-26 | 投票计分与每日正向上限 | 开发者B | 3 | must |
| PB-27 | 徽章策略与自动授予 | 开发者B | 3 | must |
| PB-28 | 学期周期 AcademicTerm 与排行榜服务 | 开发者A | 3 | should |
| PB-29 | 前端：悬赏对话框、倒计时、声誉主页、排行榜切换 | 开发者B | 5 | must |
| PB-30 | 声誉应用层单元测试与幂等重放 Fixture | 开发者B | 5 | must |
| PB-18 | 技术债：移除 Reputation 侧行走骨架 | 开发者B | 2 | must |

承诺：42 故事点；团队容量：按 80% 规划（约 34 SP 有效产能，超出部分作为缓冲区）

依赖与约束：
- 依赖 Sprint1 已交付的 Q&A 全部 API 与 QaQueryApi。
- 只删除 Reputation 包内的 @EventListener 行走骨架；Discovery 包监听器保留空实现，Sprint3 处理。
- 声誉余额必须等于 rep_ledger 流水总和，禁止直接 UPDATE rep_account。
- 所有事件处理器必须幂等，靠 (eventId, userId, reason) 唯一键防重。

## 每日站会摘要

| 日期 | 汇报人 | 昨日完成 | 今日计划 | 阻碍 | 处理方案 |
|---|---|---|---|---|---|
| 2026-11-30 | 开发者A | 拉取 develop，新建 feature/20-reputation-account-rulebook，读完领域层接口定义 | 实现 ReputationRulebook 与 ReputationAccount 的 applyReputation | 无 | — |
| 2026-11-30 | 开发者B | 新建 feature/24-bounty-leaderboard-badge，梳理 Bounty 状态机 | 实现 Bounty 的 open / award / ensureOpen | 无 | — |
| 2026-11-30 | SM | 看板 Sprint2 PBI 全部就位、sprint-2.md 建立、CI 门禁 PR 已发起 | 催 CI PR 评审并合并，手动跑一次 develop CI | CI PR 无人评审 | @PO 与两名开发者当天完成评审并 squash 合并 |
| 2026-12-01 | 开发者A | ReputationAccount 与 Rulebook 完成，单测绿 | 开始 PB-21 五个事件处理器，先写幂等测试 | outbox 事件字段命名不确定 | @PO 当天确认字段，SM 在 issue 记录结论 |
| 2026-12-01 | 开发者B | Bounty 领域方法完成，PR 已提交待评审 | 实现 BadgePolicy 与 AcademicTerm | 无 | — |
| 2026-12-01 | SM | CI 配置 PR 合并，develop 手动 CI 通过 | 巡检 In Review 列，推动互审 | 无 | — |
| 2026-12-02 | 开发者A | AnswerAccepted 处理器与幂等测试通过 | 完成 VoteCast 处理器与每日上限逻辑 | 每日上限 200 的统计口径不清 | SM 建 blocked issue，@PO 明确为“按自然日正向投票累计” |
| 2026-12-02 | 开发者B | BadgePolicy 完成并提交 PR，开发者A 已 review | 开始 PB-25 悬赏服务与到期退款 | 无 | — |
| 2026-12-02 | SM | 汇总前两日站会，看板状态与 PR 一致 | 检查 co-reputation-domain 覆盖率是否≥70% | 覆盖率当前 62% | 提醒开发者A/B 补边界用例，达标前不移动 Done |
| 2026-12-03 | 开发者A | VoteCast 处理器完成，覆盖率补到 71% | PB-22 对账服务 ReconciliationService | 无 | — |
| 2026-12-03 | 开发者B | 悬赏服务骨架完成，退款逻辑开发中 | 完成到期退款并补单测 | 无 | — |
| 2026-12-03 | SM | 覆盖率门禁已回到绿色 | 跟进悬赏结算联调顺序 | 无 | — |
| 2026-12-04 | 开发者A | 对账服务完成，PR 提交 | PB-23 查询接口与越权 403 | 无 | — |
| 2026-12-04 | 开发者B | 退款逻辑完成，PB-26 投票上限校验修复一处边界 | 补 PB-26 覆盖率并提交 PR | 无 | — |
| 2026-12-04 | SM | 两条 PR 均进入 In Review | 组织 30 分钟 Backlog 精化（PB31~PB39） | 无 | — |
| 2026-12-05 | 开发者A | PB-23 完成，越权返回 REP-3002 验证通过 | PB-28 学期周期与排行榜服务 | 无 | — |
| 2026-12-05 | 开发者B | PB-26 合并入 develop | PB-29 前端悬赏对话框与倒计时 | 无 | — |
| 2026-12-05 | SM | Backlog 精化完成，PB31~PB39 验收标准补齐 | 收集团队第4周数据，检查 DoD | 无 | — |
| 2026-12-08 | 开发者A | 排行榜服务完成，支持周/月/学期/全部 | 协助评审 PB-30 测试 Fixture | 无 | — |
| 2026-12-08 | 开发者B | 前端悬赏与声誉主页完成，排行榜切换开发中 | PB-30 应用层测试 Fixture 与幂等重放 | 无 | — |
| 2026-12-08 | SM | 第5周开始，Milestone 进度 60% | 盯两个高风险点：骨架删除范围、幂等测试证据 | 无 | — |
| 2026-12-09 | 开发者A | 评审 PB-30，指出 3 处断言需覆盖重复投递 | PB-18 只删 Reputation 侧骨架的评审配合 | 无 | — |
| 2026-12-09 | 开发者B | 应用层 Fixture 完成，同一事件投递两次不重复记账已验证 | 前端排行榜周期切换收尾 | 无 | — |
| 2026-12-09 | SM | 验证幂等测试证据已在 PR 描述中 | 收集验收自测截图 | 无 | — |
| 2026-12-10 | 开发者A | PB-18 完成，仅移除 Reputation 行走骨架，Discovery 未动 | 准备 docker compose 冒烟验证 | docker compose 起 mysql 报端口占用 | 改本地映射端口后重启，SM 记录到文档 |
| 2026-12-10 | 开发者B | 前端全部完成，typecheck 与 build 通过 | 补齐 7 项验收场景截图 | 无 | — |
| 2026-12-10 | SM | 全部验收截图归档 | 组织 Sprint 评审会与回顾会 | 无 | — |
| 2026-12-11 | 开发者A | 冒烟验证通过，ArchUnit 全绿 | 评审会演示声誉与排行榜 | 无 | — |
| 2026-12-11 | 开发者B | 演示悬赏与徽章链路 | 演示会演示悬赏结算与到期退款 | 无 | — |
| 2026-12-11 | SM | 主持评审会与回顾会，产出改进项 | Release PR 已提交 develop→main | 无 | — |

## 评审：演示结果、被接受/退回的PBI、教师反馈

评审会时间：2026-12-11
演示方式：docker compose 从 v0.3.0 标签启动

| PBI | 演示结果 | 结论 |
|---|---|---|
| PB-20 ~ PB-23 | 采纳 +15、投票计分、账本与对账一致、越权 403 | 接受 |
| PB-24 ~ PB-27 | 悬赏冻结、结算、到期退款、徽章自动授予 | 接受 |
| PB-28 | 排行榜四周期切换正常 | 接受 |
| PB-29 | 前端悬赏对话框、声誉主页、排行榜 | 接受 |
| PB-30 | 事件重放两次，声誉与徽章不重复增加 | 接受 |
| PB-18 | Reputation 骨架已移除，Discovery 骨架保留 | 接受 |

教师反馈：
1. 幂等测试建议补充 outbox 并发重复投递场景（已建 issue 进 Sprint3）。
2. 排行榜缓存策略 Sprint3 需说明。

Sprint Goal：达成。

## 数据

完成故事点：42 / 42
燃尽图截图：见 docs/assets/sprint2-burndown.png
PR平均周转时间：约 5.5 小时
CI红灯次数：3 次（覆盖率门禁 1 次、编译 1 次、集成测试 1 次）
MTTR故障恢复时长：平均约 40 分钟

## 回顾

做得好：
1. 声誉全部走账本流水，未出现直接改余额的情况。
2. 幂等测试前置编写，评审时一次通过。
3. GitHub 网页完成 Milestone、看板、PR 评审，IDEA 只用于写码。

待改进：
1. 覆盖率门禁临近截止才补齐，前松后紧。
2. In Review 列曾积压 2 条 PR 超过半天无人评审。
3. 集成测试失败被允许忽略，风险后置。

改进行动：
- [ ] 开发者A｜把覆盖率检查提前到开发第 2 天执行（Sprint3 tech-debt issue）
- [ ] SM｜设置 PR 超 4 小时未评审的提醒规则（Sprint3 tech-debt issue）
- [ ] 开发者B｜Sprint3 集成测试不再 continue-on-error（Sprint3 tech-debt issue）
