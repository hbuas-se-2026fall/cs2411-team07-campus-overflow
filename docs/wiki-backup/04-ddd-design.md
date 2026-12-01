```
# DDD领域驱动设计
## 1. 子域划分
| 子域 | 子域类型 | 限界上下文 | 开发状态 |
| ---- | ---- | ---- | ---- |
| 课程问答 | 核心域 | Q&A | ✅ Sprint1已实现 |
| 声誉与激励 | 核心域 | Reputation | 🔜待实现 |
| 身份与账号 | 支撑子域 | Identity | ✅基础实现 |
| 内容发现、通知 | 通用支撑子域 | Discovery | 🔜待实现 |

## 2. 上下文映射
> 【此处粘贴上下文映射截图链接】
1. Identity → Q&A / Reputation / Discovery：开放主机服务OHS；同步查询用户信息；异步接收UserRegisteredEvent
2. Q&A → Reputation：客户-供应商模式；Q&A发布事件，Reputation消费；同时提供QaQueryApi供声誉模块同步查询
3. Q&A → Discovery：遵奉者模式；Q&A的事件驱动Discovery投影数据更新
4. Reputation → Discovery：遵奉者模式（Sprint2上线后生效）
5. 所有上下文依赖 co-shared-kernel 共享内核

## 3. 统一语言词汇表（Q&A）
| 术语 | 含义 |
| ---- | ---- |
| Question | 问题聚合根，学生发布的课程问题 |
| Answer | 回答聚合根，针对问题的回复 |
| Accept | 采纳，提问者标记某条回答为本问题满意答案 |
| Endorse | 教师认证，教师标记高质量回答 |
| Vote | 投票，支持/反对问题或回答 |
| Comment | 评论，对问题或回答发表简短评论 |
| SoftDelete | 软删除，数据保留在数据库，前端不可见 |
| ActorManagesCourse | 该用户拥有课程管理权限（教师） |

## 4. Sprint1领域事件目录
| 领域事件 | 发布方 | 当前订阅者状态 |
| ---- | ---- | ---- |
| QuestionPostedEvent | Q&A | Reputation、Discovery行走骨架空消费 |
| QuestionEditedEvent | Q&A | 行走骨架空消费 |
| AnswerSubmittedEvent | Q&A | 行走骨架空消费 |
| AnswerAcceptedEvent | Q&A | 行走骨架空消费 |
| AnswerEndorsedEvent | Q&A | 行走骨架空消费 |
| VoteCastEvent | Q&A | 行走骨架空消费 |
| CommentPostedEvent | Q&A | 行走骨架空消费 |
| ContentDeletedEvent | Q&A | 行走骨架空消费 |

## 5. Q&A上下文领域模型说明
- 聚合根：Question、Answer；Vote、Comment属于从属实体，不独立聚合；
- 业务约束封装在聚合内部，例如：只有提问者可以采纳回答，只有教师可以执行endorse认证；
- 聚合使用静态工厂方法创建；reconstitute方法仅仓储重建对象，不再执行业务校验；
- 计数器（投票数、回答数等）不允许直接set，使用仓储原子adjust更新，防止并发问题。
```
