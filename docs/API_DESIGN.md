# API 设计

以下为规划路径。采用现有认证头、响应包、分页、异常和接口文档机制，实际样式在阶段 0 核对。终端学习 DTO 独立建模。每项读写映射到 [角色权限](ROLE_PERMISSION.md) 中对应动作和 [数据权限](DATA_PERMISSION.md) 中对应上下文。

| 编号 | 接口资源或动作（均在 `/edu`） | 要点 |
| --- | --- | --- |
| LMS-01 | `/scopes`，`/scopes/{id}/revoke`，`/scopes/audit` | 功能与范围耦合，查询有效权限及审计，角色与菜单使用现有系统接口。 |
| LMS-02 | `/org-units`，`/majors`，`/grade-levels`，`/admin-classes` | 列表、详情、新建、维护、停用及统计。 |
| LMS-03 | `/academic-years`，`/semesters`，`/teachers`，`/students` | 状态动作 `activate`、`transfer`、`archive`、`disable`。 |
| LMS-04 | `/batches/{kind}/template`，`/batches/{kind}/validate`，`/batches/{id}/commit`，`/batches/{id}`，`/batches/{kind}/export` | 确认时重查权限及数据，建账号使用独立权限，批次可查询。 |
| LMS-05 | `/courses`，`/courses/{id}/copy`，`/courses/{id}/favorite`，`/courses/{id}/archive` | 按参与关系、状态、分类和学期筛选，复制按资源类型授权。 |
| LMS-06 | `/runs/offerings`，`/runs/classes`，`/runs/members`，`/runs/adjustments/{targets,transfer,merge,history}` | 班级与开课核对实际父链，转班及合班核对两班相同的操作权限和范围。 |
| LMS-07 | `/courses/{id}/members`，`/classes/{id}/members`，`/classes/{id}/invitations`，`/invitations/redeem`，`/join-applications` | 服务端解析邀请目标，审批及委派单独授权和审计。 |
| LMS-08 | `/workspaces`，`/workspaces/{kind}/summary`，`/courses/{id}/context` | 入口由授予能力控制，摘要子项分别按能力及数据范围计算。 |
| 单校及学期 | `/brand/school-login`，`/runs/offerings/mine`，`/runs/classes/mine`，`/invitations/learning/semesters` | 初始租户来自服务器配置，登录继续使用原生接口。查询按本人实际参与关系与学期限定。 |
| 标准课程 | `/standard-courses`，`/standard-courses/state` | 学校租户内的标准课程独立维护，服务器签发编号，动态列表和维护权限分开。 |
| LMS-09 | `/chapters`，`/chapters/{detail,move,copy,publish,withdraw,progress}`，`/chapters/learn/{detail,file,record}` | 教师按课程管理，学生按实际在班关系及可见发布版访问。完成时间由服务端写入。 |
| LMS-10 | `/resources`，`/resources/{folders,upload,rename,move,copy,content}` | 缺省 `courseId` 表示本人资源库。下载与预览均走鉴权接口，禁止返回原生存储键。 |
| LMS-11 | `/announcements`，`/announcements/{publish,withdraw,stats,learn}`，`/announcements/learn/read` | 班级公告以最新已到发布时间的版本显示。阅读操作按当前班级版本和本人去重。 |
| LMS-12 | `/tasks`，`/task-publishes`，`/task-publishes/{id}/withdraw`，`/tasks/self` | 管理与个人任务查询分别授权，统计口径与目标一致。 |
| LMS-13 | `/homeworks`，`/homeworks/{id}/copy`，`/homeworks/{id}/publishes` | 以当前模板与规则版本生成按班发布快照。 |
| LMS-14 | `/homework-publishes/{id}/submissions`，`/homework-publishes/{id}/self/submission`，`/homework-submissions/{id}/grading` | 本人保存草稿及提交，管理批改、退回、发布、附件及导出。 |
| LMS-15 | `/experiments`，`/experiments/{id}/steps`，`/experiments/{id}/publishes` | 快照固定步骤顺序、必做项及评分规则。 |
| LMS-16 | `/experiment-publishes/{id}/self/submission`，`/experiment-submissions/{id}/grading`，`/experiment-submissions/{id}/report` | 草稿、提交、逐步骤评分、报告及导出，报告依管理权限与本人路径分别返回。 |
| LMS-17 | `/activities`，`/activities/{id}/control`，`/activities/{id}/participation`，`/activities/{id}/stats` | 服务端控制状态，参与、选人、补录和导出使用独立动作。 |
| LMS-18 | `/question-banks`，`/questions`，`/papers`，`/papers/{id}/build` | 版本化题目、试卷和抽题配置，导入导出受授权约束。 |
| LMS-19 | `/exams`，`/exams/{id}/attempts/self`，`/attempts/{id}/answers`，`/attempts/{id}/submit`，`/exams/{id}/grading` | 本人入口由服务端身份绑定，另提供成绩公开、分析和导出动作。 |
| LMS-20 | `/grade-rules`，`/grade-batches`，`/grade-batches/{id}/publish`，`/grades/self` | 加权计算、调整、审核、撤回、追踪和导出，成绩按批次发布。 |
| LMS-21 | `/analytics`，`/analytics/self`，`/analytics/compare`，`/analytics/export` | 返回统计口径和时间窗口，聚合及导出范围与权限一致。 |
| LMS-22 | `/discussions`，`/groups`，`/notifications` | 讨论与小组均绑定资源上下文；收件箱绑定本人。 |
| LMS-23 | `/archives`，`/archives/{id}/corrections` | 查阅、执行归档和特殊更正有独立能力及审计。 |
| LMS-24 | 贯穿全部接口 | 字段最小化、输入验证、授权、日志、异常及可观测性。 |

既有 REST 风格核验后定稿，列表选择 `GET`，新增和不可逆业务动作优先 `POST`，修改遵循项目现有 `PUT` 或 `PATCH` 约定。提交内容大小、页长、过滤条件及上传大小限制均在服务端执行。数据冲突和版本过期返回可识别的业务错误码或现有等效格式。按动作、操作者、业务目标限定幂等键，禁止用客户端身份和设备时钟作为授权或考试时间依据。

## S2-01 实际接口

统一前缀 `/admin-api/edu`。学年与学期的日期为 `YYYY-MM-DD`。

| 接口 | 动作权限与规则 |
| --- | --- |
| `GET /calendar/{years,semesters}/page`、`GET /calendar/capabilities` | `edu:calendar:list`，列表及计数按学年过滤，能力接口返回当前可用按钮范围。 |
| `GET /calendar/{years,semesters}/get?id=` | `edu:calendar:query`，匹配真实归属。 |
| `POST /calendar/{years,semesters}/create` | `edu:calendar:add`，学年需租户级，学期按真实学年校验。 |
| `PUT /calendar/{years,semesters}/{update,archive}?id=` | 分别使用 `edu:calendar:edit`、`edu:calendar:archive`。归档为终态。 |
| `PUT /calendar/semesters/enabled?id=&enabled=`、`PUT /calendar/semesters/current?id=` | `edu:calendar:activate`，设置当前学期需租户级，当前学期应处于启用状态。 |
| `GET /scopes/page`、`POST /scopes/grant`、`PUT /scopes/revoke?id=` | 分别使用 `edu:scope:list/grant/revoke`，另校验本租户内置管理员身份。 |

## S2-02 与 S2-03 实际接口

统一前缀 `/admin-api/edu`。

| 接口 | 动作权限与规则 |
| --- | --- |
| `GET /org/{kind}/page|get`、`POST /org/{kind}/create`、`PUT /org/{kind}/update|enabled` | `edu:org:list/query/add/edit/disable`，按教学组织实际归属校验。 |
| `GET /org/statistics` | `edu:org:stats`，统计查询应用动作的学院范围。 |
| `GET /scopes/org/page`、`POST /scopes/org/grant`、`PUT /scopes/org/revoke` | 由受保护的内置管理员为教学组织和师生档案动作配置租户或学院范围。 |
| `GET /profiles/{kind}/page|get|history`、`POST /profiles/{kind}/create`、`PUT /profiles/{kind}/update|transfer|state` | `kind` 为 `TEACHER` 或 `STUDENT`。使用 `edu:profile:list/query/add/edit/transfer/state`。归属变更同时校验原归属和目标。 |

## S2-04 实际接口

统一前缀 `/admin-api/edu/batches`。

| 接口 | 动作权限与规则 |
| --- | --- |
| `GET /{kind}/template`、`POST /{kind}/validate` | `edu:batch:validate`，仅接受模板对应的 XLSX 文件，最多 200 行和 2 MB。预检记录原始行号及错误信息。 |
| `GET /page|get` | `edu:batch:list`，按批次所有者及学院授权过滤。 |
| `POST /commit?id=` | `edu:batch:commit`，重查班级、账号和编号。创建学生账号另外需要 `edu:batch:account` 及原生 `system:user:create`。通过预检的批次两小时内可提交。 |
| `GET /profiles/{kind}/export`、`GET /organizations/{kind}/export` | `edu:batch:export`，将学院范围及筛选条件应用于查询，每次最多 5000 条。 |

## S3 实际接口

统一前缀 `/admin-api/edu`。品牌编辑使用若依系统参数修改权限。

| 资源 | 主要操作 |
| --- | --- |
| `/brand/public`、`/brand`、`/management/overview` | 读取公开品牌、修改品牌、读取当前用户各业务动作所允许的教学概览 |
| `/courses` | 课程分页、范围内筛选、详情、维护、封面、状态、复制、收藏及课程团队 |
| `/runs/offerings`、`/runs/classes` | 保存开课、发布、结束、归档，维护独立教学班 |
| `/runs/classes/mine`、`/runs/members` | 我的教学班分页及学期筛选；名单、行政班导入、批量移除、变更历史和 Excel 导出 |
| `/invitations` | 教学班邀请码生成、停用及审批；学习端预览、加入、本人申请及本人课程 |
| `/workspaces/teaching`、`/workspaces/learning` | 用当前权限复核各门户进入资格 |
| `/teaching-tasks`、`/teaching-tasks/options` | 查询按学期、组织、专业、年级、行政班、审核状态及教师未分配标记过滤；维护支持团队分配与计划课时。 |
| `/teaching-tasks/submit`、`/teaching-tasks/approve`、`/teaching-tasks/return` | 送审、审核通过和退回。写入校验当前任务修订号，退回须填写原因。 |
| `/teaching-tasks/history`、`/teaching-tasks/export` | 读取范围内的历史及快照；按当前筛选和独立导出权限输出 Excel，最多 5000 条。 |
