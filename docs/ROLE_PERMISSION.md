# 功能权限与角色模板

下表每行以 `edu:<域>:<动作>` 展开。S2-01 已注册 `calendar` 的六项权限及 `scope:list/grant/revoke`，授权历史在 `scope:list` 页面显示。独立的 `scope:audit` 与其余业务权限随对应功能交付。系统管理沿用 RuoYi 原生权限。

| 域 | 动作 |
| --- | --- |
| `scope` | `list`, `grant`, `revoke`, `audit` |
| `org` | `list`, `query`, `add`, `edit`, `disable`, `stats` |
| `calendar` | `list`, `query`, `add`, `edit`, `activate`, `archive` |
| `profile` | `list`, `query`, `add`, `edit`, `transfer`, `state` |
| `batch` | `list`, `validate`（含模板）, `commit`, `export`, `account`（同时需原生 `system:user:create`） |
| `course` | `list`, `query`, `add`, `edit`, `copy`, `favorite`, `archive`, `team` |
| `offering` | `list`, `edit`（新增和修改）, `state` |
| `class` | `list`, `edit`（建班、修改与状态）, `members`, `roster`（导入与移除）, `export`, `transfer`, `merge` |
| `operations` | `query`（按角色同动作的学院范围计算教学运行统计） |
| `invite` | `list`, `edit`（生成、停用及重发）, `join`, `approve` |
| `workspace` | `teaching`, `learning`, `academic`, `supervision` |
| `chapter` | `list`, `query`, `add`, `edit`, `move`, `copy`, `remove`, `preview`, `publish`, `withdraw`, `learn`, `progress` |
| `resource` | `personal`（本人资源库）。课程库由 `edu:course:resources`、`edu:course:resources-edit` 分别控制查看与维护。 |
| `announcement` | `list`, `query`, `add`, `edit`, `publish`, `withdraw`, `read`, `stats` |
| `task` | `list`, `query`, `publish`, `withdraw`, `stats`, `self` |
| `homework` | `list`, `query`, `add`, `edit`, `copy`, `publish`, `withdraw`, `submit`, `self`, `grade`, `return`, `publishGrade`, `batchDownload`, `export` |
| `experiment` | `list`, `query`, `add`, `edit`, `publish`, `withdraw`, `submit`, `self`, `grade`, `return`, `publishGrade`, `report`, `export` |
| `activity` | `list`, `query`, `add`, `edit`, `control`, `participate`, `pick`, `correct`, `stats`, `export` |
| `question` | `list`, `query`, `add`, `edit`, `copy`, `favorite`, `remove`, `organize`, `share`, `import`, `export`, `stats` |
| `paper` | `list`, `query`, `add`, `edit`, `build`, `preview`, `copy`, `export` |
| `exam` | `list`, `query`, `add`, `edit`, `publish`, `withdraw`, `participate`, `self`, `grade`, `publishGrade`, `analyse`, `export` |
| `grade` | `list`, `query`, `rule`, `calculate`, `adjust`, `review`, `publish`, `withdraw`, `export`, `self`, `audit` |
| `analytics` | `list`, `query`, `compare`, `alert`, `export`, `self` |
| `discussion` | `list`, `query`, `post`, `reply`, `like`, `report`, `moderate`, `stats` |
| `group` | `list`, `query`, `manage`, `join`, `assign`, `contribute` |
| `notification` | `list`, `query`, `read`, `manage` |
| `archive` | `list`, `query`, `execute`, `correct` |

## 默认模板矩阵（建议配置）

单元内容是上表域与动作的选配。未列的能力默认无授权。模板权限及作用域由管理员配置，保留内置管理员原有机制。

| 普通角色模板 | 预置功能权限 | 初始范围 |
| --- | --- | --- |
| 教师 | `workspace.teaching`，`course` 全动作，`offering` 与 `class` 除归档和合班外各动作，`member.list/add/edit/remove`，`invite.list/add/revoke/approve`，`chapter`、`resource`、`announcement`、`task`、`homework`、`experiment`、`activity`、`question`、`paper`、`exam` 的管理动作，`grade.list/query/rule/calculate/adjust/review/publish/withdraw/export/audit`，`analytics.list/query/compare/alert`，`discussion` 全动作，`group.list/query/manage/assign`，`notification.list/query/read` | 课程团队获授的课程与任课班，个人资源按本人，建课需要显式组织范围。`invite.approve` 受班级范围约束。 |
| 学生 | `workspace.learning`，`course.list/query/favorite`，`invite.join/apply`，`chapter.list/query/learn`，`resource.list/query/download/preview`，`announcement.list/query/read`，`task.self`，`homework.self/submit`，`experiment.self/submit/report`，`activity.list/query/participate`，`exam.self/participate`，`grade.self`，`analytics.self`，`discussion.list/query/post/reply/like/report`，`group.list/query/join/contribute`，`notification.list/query/read` | 当前用户的有效入班关系、业务受众及本人记录。邀请码入口按服务端映射和入班资格判断。 |
| 助教 | `workspace.teaching`，`course.list/query`，`class.list/query`，`task.list/query/stats`，`homework.list/query/grade/return`，`experiment.list/query/grade/return/report`，`announcement.list/query`，`notification.list/query/read` | 明确授权的指定教学班和动作。 |
| 教务管理员 | `workspace.academic`，`org`、`calendar`、`profile`、`batch` 各动作，`offering` 与 `class` 各动作，`member.list`，`analytics.list/query/compare/export`，`archive.list/query/execute` | 显式授权的全校或组织。 |
| 学院管理员 | `workspace.academic`，`org`、`profile`、`offering`、`class` 各动作，`calendar.list/query`，`batch.list/validate/commit/export`，`analytics.list/query/compare/export` | 指定学院。 |
| 教研室主任 | `workspace.academic`，`org.list/query`，`course.list/query`，`offering.list/query`，`class.list/query`，`analytics.list/query/compare` | 指定教研室和课程。 |
| 教学督导 | `workspace.supervision`，`course.list/query`，`class.list/query`，`chapter.list/query`，`activity.list/query/stats`，`analytics.list/query/compare` | 指定学院或课程。统计详情按隐私策略最小化。 |
| 实验室管理员 | `workspace.teaching`，`experiment.list/query`，`resource.list/query/upload/preview/download/edit/folder` | 指定实验资源，或经单独授权的课程范围。 |

教师模板中“管理动作”指对应域权限清单去掉学习者动作 `learn`、`self`、`submit`、`participate`。其他如下载与预览仍须匹配资源范围。角色管理页、功能菜单和前端按钮复用 RuoYi 动态机制。对普通授权管理员，允许发放的模板和范围由经验证的授权链决定，教学页面单独核验后端能力。

V013 在本校租户初始化行政管理人员、院长、教研室主任、专任教师、学生五个原生角色。默认部门范围分别为自定义、部门及下级、本部门、本人、本人。角色可自由调整。按学院等教学范围读取的数据仍须取得同一角色对对应动作的教学授权。迁移只为首次新增的模板赋予菜单，无自动用户分配。超级管理员继续使用原生角色。

V015 下的学期教学任务分别注册 `edu:teaching-task:query/edit/submit/review/export`。管理员在原生角色页面按职责勾选课程监管目录、学期教学任务菜单及相应按钮，并配置该角色的部门范围。迁移新增菜单定义，现有模板和自定义角色的关联保持原样。
