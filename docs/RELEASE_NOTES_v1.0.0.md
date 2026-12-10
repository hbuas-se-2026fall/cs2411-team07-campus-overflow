# CampusOverflow v1.0.0 发布说明

> 发布日期：2026-12-10　|　仓库：`hbuas-se-2026fall/cs2411-team07-campus-overflow`　|　团队：cs2411-team07

本文档同时作为 GitHub Release 的正文，也是 PB-46「docker compose 一键部署 v1.0 并编写 Release Notes」的交付物。

---

## 一、本次发布内容

v1.0.0 是 CampusOverflow 校园问答平台的第一个完整版本，按 DDD 划分为四个有界上下文，均已交付并通过测试。

| 上下文 | 交付能力 |
| --- | --- |
| **Identity 身份与课程** | 学生/教师/助教注册登录、会话与 CSRF 双提交、课程创建与加入、角色权限矩阵、账号禁用 |
| **Q&A 问答** | 提问、回答、投票、评论、采纳最佳答案、问题编辑与删除、分页检索、Markdown 渲染 |
| **Reputation 声誉** | 声誉账户开立、答题与采纳的声誉结算、徽章自动发放、悬赏发布与结算、排行榜 |
| **Discovery 内容发现** | 中文标签搜索（MySQL ngram）、相关问题推荐、@提及解析、站内通知与未读计数 |

技术栈：Java 21 · Spring Boot 3.4.5 · MySQL 8.0.39 · Redis 7 · Flyway · React 18 · Vite 5 · TypeScript。

---

## 二、一键部署

### 2.1 环境要求

- Docker Engine 24+ 与 Docker Compose v2
- 至少 4 GB 可用内存（MySQL + Redis + 后端 + 前端）

### 2.2 启动命令

```bash
# 仅启动应用（MySQL、Redis、后端、前端）
docker compose -f deploy/docker-compose.yml up -d --build

# 同时启动监控（Prometheus + Grafana）
docker compose -f deploy/docker-compose.yml --profile observability up -d --build
```

首次启动会自动执行 Flyway 迁移并写入演示数据（`demo` profile）。

### 2.3 服务端口

| 服务 | 地址 | 说明 |
| --- | --- | --- |
| 前端 | http://localhost | Nginx 托管静态资源，`/api` 反向代理到后端 |
| 后端 API | http://localhost:8080 | Swagger UI：`http://localhost:8080/swagger-ui/index.html` |
| MySQL | localhost:3307 | 库名 `campus_overflow`，用户 `campus` |
| Redis | localhost:6379 | 会话与缓存 |
| Prometheus | http://localhost:9090 | 需 `--profile observability` |
| Grafana | http://localhost:3000 | 需 `--profile observability`，默认账号 `admin/admin` |

### 2.4 演示账号

| 角色 | 账号 | 密码 |
| --- | --- | --- |
| 系统管理员 | `admin01` | `Campus2026` |
| 教师 | `T2001` | `Campus2026` |
| 助教 | `TA3001` | `Campus2026` |
| 学生 | `2023001` / `2023002` / `2023003` | `Campus2026` |

演示数据包含 20 条问题、16 个标签、4 组回答、2 次采纳、若干投票与 1 个进行中的悬赏，可直接用于答辩演示。

### 2.5 常用运维命令

```bash
# 查看状态
docker compose -f deploy/docker-compose.yml ps

# 查看后端日志
docker compose -f deploy/docker-compose.yml logs -f backend

# 停止并保留数据
docker compose -f deploy/docker-compose.yml down

# 停止并清空数据卷（会删除演示数据）
docker compose -f deploy/docker-compose.yml down -v
```

---

## 三、质量数据

| 指标 | 数值 |
| --- | --- |
| 自动化用例 | 153 条（后端单元 131、架构 1、前端组件 14、集成 3、端到端 4） |
| 用例通过率 | 100% |
| 领域层行覆盖率 | Discovery 91.0%、Q&A 78.2%、Identity 75.7%、Reputation 70.8% |
| 覆盖率门禁 | 70%（CI 与本地构建均强制执行） |
| 端到端稳定性 | 4 条旅程 × 10 轮 = 40 次全部通过 |
| CI 通过率 | 96.7%（30 次运行中 29 次成功） |

---

## 四、部署注意事项

1. **生产环境必须替换的变量**：`MYSQL_ROOT_PASSWORD`、`DB_PASSWORD`、`CO_FIELD_KEY`、`GRAFANA_PASSWORD`。默认值仅用于本地演示。
2. **关闭演示数据**：将 `SPRING_PROFILES` 从 `prod,demo` 改为 `prod`，否则每次启动都会写入演示内容。
3. **HTTPS 部署**：设置 `COOKIE_SECURE=true`，否则会话 Cookie 不会带 Secure 标记。
4. **镜像加速**：MySQL 与 Redis 使用 `m.daocloud.io` 镜像源，若网络环境不同可替换为官方镜像。

---

## 五、已知限制

| 项 | 说明 |
| --- | --- |
| 端到端测试范围 | 采用 API 拦截模式，不连接真实后端；真实链路由集成测试（Testcontainers）覆盖 |
| SSE 实时通知（PB-43） | 本版本未实现，通知通过轮询获取，已列入后续迭代 |
| 压力测试（PB-45） | 未执行，无并发容量数据 |
| 管理后台页面（PB-47） | 仅提供接口，无独立管理界面 |

---

## 六、回滚

```bash
# 回退到上一个标签
git checkout v1.0-final
docker compose -f deploy/docker-compose.yml up -d --build
```

数据卷 `mysql-data` 不受影响；如需彻底重置，执行 `down -v` 后重新启动。

---

## 七、相关文档

- 产品待办列表：[`ProductBacklog.md`](../ProductBacklog.md)
- 架构决策记录：[`docs/adr/`](adr/)
- 测试报告：[`docs/defense/D4-测试报告.md`](defense/D4-测试报告.md)
- 协作报告：[`docs/defense/D5-Git协作报告.md`](defense/D5-Git协作报告.md)
- 敏捷过程证据：[`docs/defense/D3-敏捷过程证据包.md`](defense/D3-敏捷过程证据包.md)
