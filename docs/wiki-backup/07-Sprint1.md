```
# Sprint1｜问答核心闭环
> Sprint Goal：学生可以在前端完成“提问 → 回答 → 投票 → 评论 → 采纳”完整问答闭环，教师可以对优质回答认证、删除违规内容；Q&A领域、应用层测试全部通过。
- 时间：第2-3周
- Scrum Master：巩晓荣
- main分支版本标签：`v0.2.0`
- 预估故事点：43点

## ✅已完成PBI
PB‑06 ~ PB‑19
1. Q&A全部领域层实现 Question / Answer / Vote / Comment以及对应值对象
2. Q&A应用层CommandService / QueryService实现
3. QaQueryApiImpl对外查询接口（为Sprint2声誉模块预留）
4. 行走骨架：Reputation、Discovery监听器空实现，防止发件箱事件阻塞
5. 前端：提问回答编辑删除、评论回复、权限按钮、业务错误码提示
6. CI渐进门禁加入Q&A模块，co‑qa‑domain覆盖率≥70%
7. qa.http冒烟测试脚本完成

## 📊过程工件
1. GitHub Milestone链接：【粘贴Sprint1 Milestone网页链接】
2. 燃尽图截图：【粘贴图片链接】
3. 已合并PR清单：仓库Pull Requests筛选Milestone=Sprint1

## Sprint评审会记录
- 演示环境：docker compose dev profile
- 验收结果：全部Must级PBI满足DoD；Q&A领域、应用层测试全绿；ArchUnit架构测试通过
- 教师反馈：【填写评审老师反馈】

## Sprint回顾会记录
### 做得好
1.
### 遇到阻碍
1. 发件箱阻塞问题，解决：实施行走骨架，监听器临时空实现
2.
### 改进行动项
- [ ] 行动描述，负责人【】，关联Issue#【】

## 遗留技术债
> tech‑debt Issue#18：Sprint2移除Reputation行走骨架；Sprint3移除Discovery行走骨架；
> 声誉、推荐相关业务功能放到Sprint2/Sprint3实现。
```
