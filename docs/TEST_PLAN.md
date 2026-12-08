# 测试计划与需求追踪

矩阵每行以需求编号连接 [需求](PROJECT_REQUIREMENTS.md)、[页面](PAGE_MAP.md) 与 [接口](API_DESIGN.md) 中的同编号条目，并列出对应 [逻辑表](DATABASE_DESIGN.md)、[功能权限](ROLE_PERMISSION.md) 域及用例。一项需求下的按钮和端点在实现时补充独立测试与结果。当前业务用例均为计划，执行状态统一为未验证。

| 需求 | 数据表或实体 | 权限域 | 用例与预期 |
| --- | --- | --- | --- |
| LMS-01 | `system_users`、角色与菜单关联、`edu_scope_assignment`、`edu_resource_grant` | 原生系统、`scope` | T01 自定义角色获得既有功能并可批量撤销。核对权限归属与审计，保护管理权限。 |
| LMS-02 | `edu_org_unit`、`edu_major`、`edu_grade_level`、`edu_admin_class` | `org` | T02 创建有效层次，重复、非法归属和停用关联按规则处理，统计只覆盖授权组织。 |
| LMS-03 | `edu_academic_year`、`edu_semester`、`edu_teacher_profile`、`edu_student_profile` | `calendar`、`profile` | T03 并发激活当前期、教师调动和学生转班，历史完整，越界修改被拒。 |
| LMS-04 | `edu_import_batch` | `batch` | T04 下载模板，预检标明错误行，重复提交幂等，确认前变更归属时拒绝越界写入，导出按实际授权。 |
| LMS-05 | `edu_course`、`edu_course_favorite` | `course` | T05 自定义教学角色进入工作台和建课，搜索过滤生效，复制内容选择正确，历史留在原课程。 |
| LMS-06 | `edu_course_offering`、`edu_teaching_class` | `offering`、`class` | T06 同期开三个班，验证共享内容及名单隔离，转班合班保留历史。 |
| LMS-07 | `edu_course_member`、`edu_teaching_class_member`、`edu_course_invitation`、`edu_join_application` | `member`、`invite` | T07 入班审批及并发次数限制。移除成员后，旧会话重新读取课程、文件、任务均被拒。 |
| LMS-08 | 课程、开课、班级、任务和活动数据投影 | `workspace`、各卡片动作 | T08 自定义混合权限显示相应门户。在浏览器中切班、多标签、刷新和会话撤销后，页面显示正确上下文。 |
| LMS-09 | `edu_chapter`、`edu_content_block`、`edu_learning_record` | `chapter` | T09 发布多类内容块，校验目录环、开放时间、先修条件及重复完成。三班共享内容且进度分别归班。 |
| LMS-10 | `edu_resource`、`edu_resource_folder`、`edu_resource_reference` | `resource` | T10 上传、授权预览和下载成功，超限文件及非法类型拒绝，撤权后私有文件不可访问，引用中文件删除被拒。 |
| LMS-11 | `edu_announcement`、`edu_announcement_read`、统一通知 | `announcement`、`notification` | T11 定时发布、置顶、已读去重及撤回，其他班不可见，通知重试保持幂等。 |
| LMS-12 | `edu_task_template`、`edu_task_publish`、`edu_task_target`、`edu_task_completion` | `task` | T12 模板版本和受众受限，修改模板后历史发布一致，任务状态与个人完成行为一致。 |
| LMS-13 | `edu_homework`、发布与目标 | `homework`、`task` | T13 定时发布、截止、补交和重交政策按快照生效，越权发布拒绝。 |
| LMS-14 | `edu_submission`、`edu_submission_version`、`edu_grading` | `homework` | T14 保存草稿、并发提交、教师退回、重交、批改与发布，成绩公开前本人不可见，批量下载按班授权。 |
| LMS-15 | `edu_experiment`、`edu_experiment_step`、发布与目标 | `experiment`、`task` | T15 同一实验模板对三班使用不同截止时间，提交及成绩隔离。 |
| LMS-16 | `edu_step_submission`、`edu_step_grading`、提交及评分 | `experiment`、`resource` | T16 截图粘贴、草稿续做、提交校验、逐步骤批改、报告和成绩发布。助教只批改已获准班级。 |
| LMS-17 | `edu_activity`、`edu_activity_participant`、`edu_activity_response` | `activity` | T17 活动启动、暂停、结束、补录及参与统计。集中签到或抢答时并发遵守活动规则，导出范围正确。 |
| LMS-18 | `edu_question_bank`、`edu_question_version`、`edu_paper`、`edu_paper_item` | `question`、`paper` | T18 题目导入、复制、版本与抽题校验，题库修改后已发布考试快照不变。 |
| LMS-19 | `edu_exam`、`edu_exam_attempt`、`edu_exam_answer`、`edu_exam_grading` | `exam` | T19 服务器时间、入场限次、断线恢复、自动与手动交卷竞争，试卷快照稳定且答案依规则公开。 |
| LMS-20 | `edu_grade_item`、`edu_grade_rule`、`edu_grade_batch`、`edu_grade_record`、`edu_grade_change_log` | `grade` | T20 规则版本调整保留原始成绩与计算依据，审核发布及撤回后本人可见性正确，导出受控。 |
| LMS-21 | 授权后的成绩与学习、活动等过程记录 | `analytics` | T21 以固定数据集比对分母、完成率、班级与历史对比，确认空数据和越界查询。 |
| LMS-22 | `edu_discussion`、`edu_group`、`edu_notification`、`edu_notification_read` | `discussion`、`group`、`notification` | T22 内容治理、组任务和贡献、通知幂等。访问原业务时重新授权。 |
| LMS-23 | `edu_archive_log`、课程及开课、班级与历史快照 | `archive` | T23 归档后只读，新学期修改不影响历史，明示授权更正保留审计。 |
| LMS-24 | 全链路 | 各功能与数据范围 | T24 前后端构建、移动端、实际部署和备份恢复，性能与安全专项。 |

## 跨模块安全与回归

工程基线在独立 MySQL 和 Redis 上执行原工程打包，使用 [API 回归](../scripts/test-baseline-api.ps1) 验证未登录拒绝、真实登录、动态菜单与角色查询、退出后的令牌失效。使用 [浏览器回归](../scripts/test-baseline-browser.cjs) 验证受限路由跳转、桌面和移动登录、真实动态路由及角色数据渲染。验收结果见 [实际进度](PROGRESS.md)。

S2-01 的 LMS-01/LMS-03 串联 V001、`/edu/calendar` 与 `/edu/scopes` 接口、`/education/calendar` 与 `/education/scopes` 页面及其 `edu:calendar:*`、`edu:scope:*` 权限。教育模块校验日期、归档和联合授权共 9 项单测。[真实 API 专项](../scripts/test-education-api.py) 验证真实普通角色、有效范围、分页总数、权限与角色撤销、多角色、第二租户和并发当前学期。[浏览器专项](../scripts/test-education-browser.cjs) 使用隔离测试库验证动态角色菜单、表单、授权及普通用户访问。

S2-02 的 LMS-02 串联 V002、`/edu/org` 与 `/edu/scopes/org` 接口和组织管理页面。`OrganizationScopeTest` 覆盖空范围和学院范围，真实 API 覆盖组织关系、停用依赖、权限隔离和租户隔离，Edge 覆盖新增、详情、统计及普通用户修改。[真实 API 专项](../scripts/test-organization-api.py) [浏览器专项](../scripts/test-organization-browser.cjs)

S2-03 的 LMS-03 串联 V003、`/edu/profiles`、档案管理页及学院授权。真实 API 覆盖双档案、调动转班、状态历史、组织依赖、普通角色可见范围及租户隔离。Edge 覆盖建档、转班、历史、归档重载。[真实 API 专项](../scripts/test-profiles-api.py) [浏览器专项](../scripts/test-profiles-browser.cjs)

S2-04 的 LMS-04 串联 V004、`/edu/batches`、Excel 导入导出页面及动作授权。真实 API 覆盖行级错误、预检后账号和归属变化、回滚、重复确认、原生账号创建、所属批次、租户隔离及导出范围。Edge 验证模板、上传、确认、批次及下载。[真实 API 专项](../scripts/test-batches-api.py) [浏览器专项](../scripts/test-batches-browser.cjs)

S3 的 LMS-05 至 LMS-08 串联 V005–V008、课程与开课、教学班名册、邀请审批和三个入口。专项覆盖管理首页读取、原生权限回归、封面、课程复制、三班名单隔离、权限撤销、并发兑换及第二租户。[课程 API](../scripts/test-courses-api.py) [开课与入班 API](../scripts/test-s3-runs-api.py) [后台和课程浏览器专项](../scripts/test-courses-browser.cjs) [工作台浏览器专项](../scripts/test-s3-runs-browser.cjs)

S3-08 的学期教学任务维护使用 V015 及 `/edu/teaching-tasks`。专项覆盖草稿和教师分配、学期筛选、并发修订、退回重提、组织与多角色隔离、撤销范围、租户隔离及 Excel。Edge 验证新建抽屉、审核、快照及真实下载。[教学任务 API](../scripts/test-teaching-tasks-api.py) [教学任务浏览器专项](../scripts/test-teaching-tasks-browser.cjs)

后续强制用例包括课程之间的隔离、助教实验批改、本人学情成绩、私有文件下载、已被开课实例引用的学期保护。批量写入待有实际操作后补充联合授权用例。

| 用例 | 验收结果条件 |
| --- | --- |
| SEC-01 动态角色 | 内置管理员创建、复制、修改、停用普通角色。账号持有多角色并可按授予能力进入一个或多个工作台。校验核心权限保护。 |
| SEC-02 权限变更 | 已登录用户在角色停用、功能权限撤销、范围撤销或成员移除后，请求即时按新状态判定。覆盖菜单、API、文件及异步导出。 |
| SEC-03 操作与范围 | 教师跨课程修改、助教跨班批改、学生读取他人成绩、督导改分及直接请求未经授权接口均被拒。覆盖分页计数、批量混合授权项及聚合。 |
| SEC-04 多角色与委派 | 同一用户角色 A 有操作权限而角色 B 仅提供另一范围时未产生交叉授权。普通授权管理员超出其授权能力、范围或可委派标志时被拒。 |
| SEC-05 文件和隐私 | 未登录与撤权后下载受限，私有文件没有公开静态入口，危险内容按规则拒绝，错误及日志不返回隐私或访问凭据。 |
| SEC-06 考试隔离 | 学员 DTO 在答案公开前无正确答案或规则，非本人尝试请求拒绝，超时和提交竞争保持最终状态一致。 |

执行时使用现有构建与测试工具，记录命令、环境、数据及退出码。每个闭环覆盖正常、空数据、参数错误、重复、权限、状态、并发与一致性。浏览器验证真实登录、菜单、路由、表单、上传、动态权限、空态、错误、移动尺寸及主要控制台错误。回归保留 RuoYi 原有登录、账户角色菜单与已验收业务。

对登录、课程列表、签到、实验上传、考试保存和集中交卷、成绩计算与导出按条件采用 50、100、300、500 并发阶梯。记录环境和数据量、并发用户、请求数、成功率、平均与 P95、CPU、内存、数据库负载、错误和瓶颈。性能门槛在代表性环境确定。缺少源码、服务或真实数据链路时分别标记未验证。
