# 页面及路由规划

路由为候选。一级工作台通过现有动态菜单和权限加载，课程子页导航按可用能力及实际数据范围形成。方案遵守 RuoYi 现有路由守卫、请求、缓存与返回入口规范，源码接入后绑定真实路由和组件。表中 `域.动作` 表示 `edu:域:动作`。

| 需求 | 页面与规划路由 | 页面入口权限 |
| --- | --- | --- |
| LMS-01 | 原系统用户、角色、部门、菜单、参数、通知、字典、在线用户、日志及监控；教学授权 `/education/scopes`，页面展示授权历史 | 原系统能力、`scope.list` |
| LMS-02 | 教学组织 `/education/org`，包含学院、教研室、专业、年级和行政班 | `org.list` |
| LMS-03 | 学年学期 `/education/calendar`，教师和学生档案与历史 `/education/profiles` | `calendar.list`、`profile.list/query` |
| LMS-04 | Excel 导入、导出和本人批次结果 `/education/batches` | `batch.list`；各选项卡及动作依实际范围展示 |
| LMS-05 | 课程监管 `/courses/manage`。教学工作台 `/teaching` 中的课程卡片、收藏、创建、复制及课程详情 | `course.list/query/edit` |
| LMS-06 | 开课与教学班 `/courses/operations`，教学工作台中的课程详情和我的教学班 | `offering.list`、`class.list/members` |
| LMS-07 | 课程详情中的团队，教学班的邀请与审批，学习工作台中的邀请码和加入申请 | `course.team`、`class.members`、`invite.list/edit/approve/join` |
| LMS-08 | 管理首页 `/index`，教学工作台 `/teaching`、学习工作台 `/learning`，平台品牌 `/platform-settings/brand` | 教学和学习入口分别使用 `workspace.teaching` 与 `workspace.learning`，品牌使用原生配置权限 |
| LMS-09 | 章节建设及学习 `/edu/courses/:courseId/chapters/:chapterId?`，班级学习进度 `/edu/classes/:classId/progress` | `chapter.list/query/learn/progress` |
| LMS-10 | 个人资源 `/edu/resources`、课程资源 `/edu/courses/:courseId/resources`，受限预览和下载 | `resource.list/preview/download` |
| LMS-11 | 课程公告 `/edu/courses/:courseId/announcements/:id?` | `announcement.list/query` |
| LMS-12 | 课程任务 `/edu/courses/:courseId/tasks`、个人待办 `/edu/learning/tasks` | `task.list/self` |
| LMS-13 | 作业模板及发布 `/edu/courses/:courseId/homeworks/:id?` | `homework.list/query` |
| LMS-14 | 作业提交 `/edu/learning/homeworks/:publishId`、批改 `/edu/classes/:classId/homeworks/:publishId/submissions` | `homework.self/grade` |
| LMS-15 | 实验模板及步骤 `/edu/courses/:courseId/experiments/:id?` | `experiment.list/query` |
| LMS-16 | 实验操作 `/edu/learning/experiments/:publishId`、批改及报告 `/edu/classes/:classId/experiments/:publishId/submissions` | `experiment.self/grade/report` |
| LMS-17 | 课堂中心 `/edu/classes/:classId/activities`、参加活动 `/edu/learning/activities/:id` | `activity.list/participate` |
| LMS-18 | 题库 `/edu/questions`、课程题库 `/edu/courses/:courseId/questions`、组卷 `/edu/papers/:id?` | `question.list`、`paper.list/query` |
| LMS-19 | 考试管理和阅卷 `/edu/classes/:classId/exams/:id?`，学习端考试及结果 `/edu/learning/exams/:id?` | `exam.list/query/grade/self/participate` |
| LMS-20 | 班级成绩 `/edu/classes/:classId/grades`、开课规则 `/edu/offerings/:id/grade-rules`、本人 `/edu/learning/grades` | `grade.list/rule/self` |
| LMS-21 | 班情对比 `/edu/analytics`、班级统计 `/edu/classes/:classId/analytics`、本人学习记录 `/edu/learning/progress` | `analytics.list/query/self` |
| LMS-22 | 讨论 `/edu/courses/:courseId/discussions/:id?`、班级分组 `/edu/classes/:classId/groups`、消息 `/edu/messages/:id?` | `discussion.list/query`、`group.list`、`notification.list/query` |
| LMS-23 | 学期及开课归档 `/edu/admin/archives/:id?` | `archive.list/query` |
| LMS-24 | 登录、权限不足、异常反馈及移动布局覆盖各相关路由 | 各入口按自身能力及资源范围控制 |

`:courseId`、`:classId` 或 `:publishId` 的变更触发上下文重新获取，清空失效选择和前任请求结果。菜单只有已交付的实际功能才显示。表中权限为相应页面、导航或入口所需能力，操作按钮及接口需校验动作权限。通用 UI 错误、登录态、禁止访问页和移动验收见 [UI 设计](UI_DESIGN.md)。
