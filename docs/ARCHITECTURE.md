# 总体架构

阶段 1 设计，源码集成点以 [已核验技术栈](TECH_STACK.md) 为依据。

教学模块采用 `yudao-module-edu`，包名 `cn.iocoder.yudao.module.edu`。管理端 Controller 按 `controller.admin` 包由 `WebProperties` 加上 `/admin-api`。`YudaoServerApplication` 扫描 `cn.iocoder.yudao.module`。采用现有 `CommonResult`、`PageResult`、校验注解、MyBatis-Plus Mapper、`TenantBaseDO` 和 `DefaultDBFieldHandler`，测试用 JUnit 5、Mockito 及隔离 MySQL 联调。服务端拓扑为 `yudao-server → yudao-module-edu → yudao-module-system → yudao-module-infra`，各层沿用 `yudao-framework`。

学年学期归 `service.academic`，数据授权归 `service.permission`，共享控制器 VO 和 DAO 按现有三级包结构组织。课程、开课、教学班、内容、资源、发布、提交、题库、考试、成绩和分析按领域逐步扩展。前端遵循 `frontend/src/api/edu`、`frontend/src/views/edu` 的模块结构，共用登录、Pinia、Axios、Element Plus 组件及路由守卫。

```mermaid
flowchart TD
  UI[管理、教学、学习工作台] --> HTTP[现有 RuoYi 认证与 API]
  HTTP --> RBAC[功能权限与动态菜单]
  HTTP --> APP[教学应用服务]
  APP --> ACCESS[教学数据权限与课程上下文]
  ACCESS --> RBAC
  APP --> ORG[教学组织与学期]
  APP --> COURSE[课程、开课与教学班]
  APP --> CONTENT[章节、资源、公告与进度]
  APP --> DELIVERY[任务、作业、实验、课堂与考试]
  APP --> OUTCOME[成绩、学情与协作]
  DELIVERY --> CONTENT
  CONTENT --> COURSE
  COURSE --> ORG
  OUTCOME --> DELIVERY
  APP --> SHARED[文件、通知、审计、导入导出]
  APP --> DB[现有数据库中的教学表]
```

| 边界 | 负责的业务与调用方式 |
| --- | --- |
| 系统基础 | 用户、角色、菜单、部门、登录会话、原有数据范围、字典、日志、在线用户与监控。教学模块通过基础服务和经核验的接口使用这些能力。 |
| 教学基础与授权 | 学院映射、专业、年级、行政班、档案、学年学期。统一教学数据权限服务输出操作授权判定与查询范围。 |
| 课程上下文 | 课程团队、开课、教学班及成员。通过上下文服务解析对象归属、开放状态、成员关系和归档状态。 |
| 内容与投放 | 章节、资源、学习记录、公告与任务发布。任务中心从各业务服务读取进展，发布服务统一管理受众和窗口。 |
| 教学过程 | 作业、实验、课堂活动、题库、在线考试。各域维护专有模板、快照、提交及评分。 |
| 教学成果 | 从评分来源读取标准化原始成绩，维护规则版本和成绩发布批次。学情按可见人、班、学期汇总。 |
| 协作 | 讨论、答疑、分组、站内消息及提醒。通过明确的服务接口或事务提交后事件订阅业务变更。 |

Controller 负责现有响应协议和输入。应用服务负责功能与数据授权、事务、状态和跨域协调。Mapper 使用结构化范围约束参数化查询。同一域维护自身数据，跨域通过服务读取或提交变更。发布、提交、评分、撤回、授权等操作保留审计。

公共服务按实际业务复用渐进建立。文件层提供授权流式访问和引用保护。通知层以稳定事件键去重并支持失败补发。缓存、调度、导入导出、日志优先复用经阶段 0 确认的能力。实时课堂先验证轮询性能，达到需求瓶颈时再评估 SSE 或 WebSocket。AI、教务对接及外部实验设施作为后续集成，执行资源放在独立隔离边界，接入前单独评审。
