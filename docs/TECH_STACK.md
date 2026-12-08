# 工程现状与技术栈

## 源码基线（2026-12-07）

源码位于 `ruoyi-vue-pro-master/`。根目录及源码子目录均无 `.git`。下载目录中的 `ruoyi-vue-pro-master.zip` 带提交标识 `cbc3ae1b768b424062b7b9a8913236646602c318`，与核查时上游 `master` 引用一致。按 ZIP CRC 对 9,938 个文件逐项比较，源码缺失、内容差异及新增均为 0（排除 Maven 生成文件）。此报告记录与发行归档的差异，Git 暂存区和本地分支历史仍不可用。源码及 SQL 中未找到 `module.edu`、`edu_scope_assignment` 或 `edu:scope:` 实现。

| 核验项 | 实际工程与证据 |
| --- | --- |
| 后端版本与模块 | RuoYi Vue Pro（芋道），根 `pom.xml` 声明 `2026.11-jdk8-SNAPSHOT` 和 Java 8 编译目标。默认 reactor 包含 BOM、framework、server、system、infra，其他业务模块为可选。 |
| 本机工具 | IDE 自带 Maven 3.9.16，本机 Java 21.0.12.1，PATH Node 20.20.2、npm 10.8.2。Java 编译目标沿用 POM。 |
| 框架版本 | `yudao-dependencies/pom.xml` 声明 Spring Boot 2.7.18、Spring Security 5.8.16、MyBatis-Plus 3.5.18.1、Redisson 4.8.0、Druid 1.2.28、Dynamic Datasource 4.6.0。版本取 POM，README 介绍存在差异。 |
| 数据库与部署 | `sql/mysql/ruoyi-vue-pro.sql` 与 `quartz.sql` 提供当前 MySQL 基线，另有多数据库脚本。`system_users`、`system_role`、`system_menu`、`system_user_role`、`system_role_menu`、`system_dept`、`system_tenant` 为基础表。配置入口在 `yudao-server/src/main/resources/application*.yaml`，挂包及启动说明见 server POM、Dockerfile 和 `script/shell/deploy.sh`。 |
| 登录与功能权限 | `AuthController`、框架 `TokenAuthenticationFilter` 与 OAuth2 token 检查实现登录和会话。`@ss.hasPermission(...)` 通过 `SecurityFrameworkServiceImpl` 转给系统 Permission API；`PermissionServiceImpl` 把菜单权限映射到启用角色，`RoleService` 识别原有超级管理员。 |
| 基础数据范围 | `DeptDataPermissionRule` 与 `DataPermissionRuleHandler` 处理部门范围；`TenantDatabaseInterceptor` 与 server 配置启用租户隔离。教学范围需绑定同一个角色的指定动作，不能用全局部门范围代替。 |
| Web 与公共能力 | 管理接口默认 `/admin-api`，由 `WebProperties` 按 `controller.admin` 包自动加前缀。响应与分页用 `CommonResult`、`PageResult`。沿用 `GlobalExceptionHandler`、系统审计、infra 文件与代码生成模块。教学文件引用及访问规则须在私有资源任务验收。 |
| 前端来源 | 后端发布包在 `yudao-ui/yudao-ui-admin-vue3` 指向独立官方 Vue 3 + Element Plus 管理端，目录含 README 和 5 个 MES 文件，缺少 `package.json` 及锁文件。已独立检出 README 指向的 Gitee 前端 `857bce902ed3d7c162e23757cb788742f5b7b2d1`，版本 `2026.11-snapshot`，Vue 3.5.41、Element Plus 2.14.4、Vite 8.2.1、TypeScript 6.0.3、pnpm 10.28.0，要求 Node ^22.22.1 或 >=24.11.0。该检出用于兼容性验证，原发布包的 5 个文件均需保留。 |

运行及测试结果以 [实际进度](PROGRESS.md) 为准。

## 教学模块源码映射

- 后端入口 `YudaoServerApplication`，Controller 接入 `WebProperties`。系统用户由 `AdminUserService` 读取，`PermissionServiceImpl.getUserRoleIdListByUserId`、`getRoleMenuListByRoleId` 提供权威关联，`RoleService.getRoleList` 和 `MenuService.getMenuList` 提供有效状态。原生 `assignUserRole`、`assignRoleMenu` 和角色更新完成相应功能缓存刷新。教学服务同时复核关联，角色停用、菜单移除及资源撤销无需重新登录。
- `TokenAuthenticationFilter` 解析访问令牌。 `TenantSecurityWebFilter` 确认身份与租户，`TenantContextHolder` 提供上下文，`TenantDatabaseInterceptor` 限制 SQL，`TenantServiceImpl.handleTenantMenu` 限制套餐分配菜单。教学域在服务层另确认令牌所属租户等于当前租户。租户切换、文件、缓存及定时任务须按各功能验收，当前教学授权走数据库读取。
- 正式 Vue 3 工作树位于 `frontend/`，上游基线提交 `857bce902ed3d7c162e23757cb788742f5b7b2d1`。使用其 `pnpm-lock.yaml` 与 `pnpm run build:local`。动态菜单由 `get-permission-info` 经 `src/store/modules/permission.ts`、路由守卫及页面解析加载，按钮通过 `v-hasPermi` 处理，实际权限由后端复核。准备脚本仅接受新目标目录。
