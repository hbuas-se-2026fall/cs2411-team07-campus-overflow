# CampusOverflow 校园问答平台

> 《软件工程》课程贯穿项目 · 团队编号 cs2411-team07
> 校园版 Stack Overflow：学生按课程与技术标签提问、回答、投票与采纳，让课程问题可检索、可沉淀。

## 1. 项目简介

CampusOverflow 面向高校师生，提供课程问答社区。系统按四个限界上下文组织：

| 上下文 | 职责 |
| --- | --- |
| Identity 身份与课程 | 注册登录、校园身份认证、教职工账号、角色、课程与课程成员 |
| Q&A 问答 | 问题、回答、评论、投票、采纳、教师认证、软删除、问题列表与详情 |
| Reputation 声誉与激励 | 声誉账本、投票/采纳计分、徽章、悬赏、排行榜、对账 |
| Discovery 内容发现 | 搜索投影、中文全文检索、相关问题推荐、@ 提及与站内通知 |

架构采用模块化单体 + 六边形分层，跨上下文只经 `*-api` 发布语言或集成事件通信。

## 2. 技术栈

| 层次 | 技术 |
| --- | --- |
| 后端 | Java 21 · Spring Boot 3.4 · Spring Security（Redis 会话 + CSRF） |
| 数据库 | MySQL 8（utf8mb4、ngram 全文索引、Flyway 迁移） |
| 缓存/会话 | Redis 7 + Spring Session |
| 前端 | React 18 · React Router 6 · TypeScript 5 · Vite 5 |
| 测试 | JUnit 5 · AssertJ · ArchUnit · JaCoCo · Testcontainers · Awaitility |
| 交付 | Docker Compose · Nginx · Prometheus · Grafana · GitHub Actions |

## 3. 一键启动（答辩演示）

```bash
git clone https://github.com/hbuas-se-2026fall/cs2411-team07-campus-overflow.git
cd cs2411-team07-campus-overflow
git checkout v1.0-final
docker compose -f deploy/docker-compose.yml up -d --build
```

启动后访问：

| 服务 | 地址 |
| --- | --- |
| 前端应用 | http://localhost |
| 后端接口 | http://localhost:8080 |
| Swagger 文档 | http://localhost:8080/swagger-ui.html |
| Prometheus | http://localhost:9090 |
| Grafana | http://localhost:3000 |

> Compose 默认以 `prod,demo` profile 启动，会自动导入 20 个演示问题。正式环境请去掉 `demo`。
> MySQL 映射到宿主机 `3307`，账号 `campus`，默认密码 `campus_dev_pwd`（可通过 `.env` 覆盖）。

## 4. 本地开发

```bash
# 1) 只起中间件
docker compose -f deploy/docker-compose.yml up -d mysql redis

# 2) 启动后端（dev profile）
cd backend
mvn spring-boot:run -pl co-bootstrap -Dspring-boot.run.profiles=dev

# 3) 启动前端
cd ../frontend
npm install
npm run dev          # http://localhost:5173
```

## 5. 测试账号

`demo` profile 启动后自动创建以下账号，密码统一为 `Campus2026`：

| 角色 | 用户名 | 姓名 | 说明 |
| --- | --- | --- | --- |
| 管理员 | `admin01` | 系统管理员 | 认证学生、创建教职工、查看对账 |
| 教师 | `T2001` | 王老师 | 课程管理者，可认证回答、发起悬赏 |
| 助教 | `TA3001` | 李助教 | 课程助教 |
| 学生 A | `2023001` | 小明 | 提问者 |
| 学生 B | `2023002` | 小红 | 回答者 |
| 学生 C | `2023003` | 小刚 | 提问与投票 |

演示数据包含 20 个问题、16 个标签，覆盖“提问→回答→投票→评论→认证→采纳→悬赏→通知”全链路。

## 6. 测试与质量门禁

```bash
# 后端：单元测试 + 领域覆盖率门禁（≥70%）+ ArchUnit + 端到端集成测试（需 Docker）
cd backend && mvn verify

# 仅架构测试
mvn test -pl co-bootstrap -Dtest=ArchitectureTest

# 前端：类型检查与构建
cd frontend && npm run typecheck && npm run build
```

| 门禁 | 要求 | 当前状态 |
| --- | --- | --- |
| 领域层行覆盖率 | ≥ 70% | 71%–91%（四个上下文） |
| ArchUnit 架构约束 | 全部通过 | 通过 |
| 单元测试 | 全部通过 | 132 个用例通过 |
| 端到端集成测试 | 链路全绿 | 通过（Testcontainers） |
| 前端类型检查与构建 | 通过 | 通过 |
| CI 流水线 | PR 与 develop 均绿 | 通过 |

## 7. 目录结构

```
backend/
├── co-shared-kernel/       共享内核：异常、Guard、Actor、事件契约、分页
├── co-identity/            身份与课程（5 层）
├── co-qa/                  问答（5 层）
├── co-reputation/          声誉与激励（5 层）
├── co-discovery/           内容发现（5 层）
└── co-bootstrap/           启动装配、安全链、发件箱、演示数据、集成测试
frontend/src/               pages / components / hooks / api
deploy/                     docker-compose、Dockerfile、nginx、prometheus
docs/                       adr / ddd / scrum / defense / reports / final
```

## 8. 团队分工

| 姓名 | Scrum 角色 | 主要职责 |
| --- | --- | --- |
| 杨梅子 | 产品负责人（PO） | 产品待办列表、优先级排序、验收标准、发版与答辩材料 |
| 巩晓荣 | Scrum Master（SM） | 过程记录、站会与回顾、CI 健康度、协作规范 |
| 赵清媛 | 开发者 A | 问答与前端模块 |
| 陈雨洁 | 开发者 B | 投票、评论、声誉与发现模块 |

各 Sprint 的角色与任务认领详见 `docs/scrum/sprint-N.md`，个人贡献详见 `docs/defense/`。

## 9. 文档索引

| 文档 | 位置 |
| --- | --- |
| 产品待办列表 | [ProductBacklog.md](ProductBacklog.md) |
| 架构决策记录（ADR） | [docs/adr/](docs/adr/) |
| DDD 设计文档 | [docs/ddd/](docs/ddd/) |
| Scrum 过程记录 | [docs/scrum/](docs/scrum/) |
| 答辩材料 | [docs/defense/](docs/defense/) |
| 测试报告与覆盖率 | [docs/reports/](docs/reports/) |
| 演示脚本与用户手册 | [docs/final/](docs/final/) |
| 错误码约定 | [docs/错误码.md](docs/错误码.md) |

## 10. 常见问题

| 现象 | 原因与处理 |
| --- | --- |
| 声誉不变化 | 声誉异步结算：事件先落 `outbox_event`，由中继投递；检查 `last_error` |
| 中文搜索没结果 | 必须使用 compose 中的 MySQL（已配置 `ngram_token_size=2`） |
| 事件重复导致重复加分 | 消费端必须幂等：账本唯一键 `(event_id, user_id, reason)` 或 `processed_event` 表 |
| 改了角色不生效 | 用户身份缓存在 Redis 会话中，需退出并重新登录 |
| 本地 `mvn verify` 失败 | 确认 Docker 已启动（Testcontainers 需要） |
