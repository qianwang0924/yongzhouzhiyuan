# 数据库逻辑设计

类型名是逻辑标注。`id` 及关联 ID 以源码核验后的主键类型为准，`code` 为有限长度字符串，`text` 为长文本，`time` 为可排序时间，`score` 为定点小数。默认主键和业务必填字段非空，业务可选字段标 `?`。命名、字段长度、索引顺序和实际 SQL 方言随各任务迁移细化。

当前 MySQL 物理基线使用 `system_users`、`system_role`、`system_dept` 等系统表，主键为 `bigint`。教学实体计划沿用 `TenantBaseDO` 与当前 `tenant_id`、审计、逻辑删除语义。权限授予、查询及业务唯一性以同一租户为边界，各迁移需用隔离测试库验证。

```mermaid
erDiagram
    SYS_USER ||--o{ EDU_COURSE_MEMBER : builds
    SYS_USER ||--o{ EDU_TEACHING_CLASS_MEMBER : participates
    EDU_ACADEMIC_YEAR ||--o{ EDU_SEMESTER : contains
    EDU_COURSE ||--o{ EDU_COURSE_MEMBER : team
    EDU_COURSE ||--o{ EDU_COURSE_OFFERING : opens
    EDU_SEMESTER ||--o{ EDU_COURSE_OFFERING : schedules
    EDU_COURSE_OFFERING ||--o{ EDU_TEACHING_CLASS : comprises
    EDU_TEACHING_CLASS ||--o{ EDU_TEACHING_CLASS_MEMBER : roster
    EDU_COURSE ||--o{ EDU_CHAPTER : shares
    EDU_CHAPTER ||--o{ EDU_CONTENT_BLOCK : orders
    EDU_COURSE ||--o{ EDU_TASK_TEMPLATE : designs
    EDU_TASK_TEMPLATE ||--o{ EDU_TASK_PUBLISH : snapshots
    EDU_TEACHING_CLASS ||--o{ EDU_TASK_PUBLISH : receives
    EDU_TASK_PUBLISH ||--o{ EDU_TASK_TARGET : addresses
    EDU_TASK_TARGET ||--o{ EDU_SUBMISSION : accepts
    EDU_SUBMISSION ||--o{ EDU_SUBMISSION_VERSION : records
    EDU_GRADE_RULE ||--o{ EDU_GRADE_RECORD : calculates
```

## 基础数据与课程核心表

| 表 | 逻辑字段（不含通用审计） | 唯一约束及主要索引 |
| --- | --- | --- |
| `edu_org_unit` | `id`, `dept_id`, `parent_id?`, `kind`, `code`, `name`, `status` | `dept_id`、`code` 唯一，`parent_id,status` |
| `edu_major` | `id`, `college_id`, `code`, `name`, `status` | `college_id,code` 唯一，`college_id,status` |
| `edu_grade_level` | `id`, `entry_year`, `name`, `status` | `entry_year` 唯一 |
| `edu_admin_class` | `id`, `college_id`, `major_id`, `grade_level_id`, `code`, `name`, `status` | `major_id,grade_level_id,code` 租户内唯一，学院范围及停用依赖索引 |
| `edu_teacher_profile` | `id`, `user_id`, `code`（工号）, `college_id`, `office_id?`, `title?`, `status` | `user_id` 和 `code` 租户内分别唯一，学院范围和教研室停用依赖索引 |
| `edu_student_profile` | `id`, `user_id`, `code`（学号）, `college_id`, `admin_class_id`, `status` | `user_id` 和 `code` 租户内分别唯一，学院范围和行政班停用依赖索引 |
| `edu_profile_history` | `id`, `kind`, `profile_id`, `event`, 原/目标学院、组织、状态和名称快照，`effective_at`, `reason?` | `tenant_id,kind,profile_id,deleted,id` |
| `edu_academic_year` | `id`, `code`, `name`, `starts_at`, `ends_at`, `status` | `code` 唯一，状态及窗口索引 |
| `edu_semester` | `id`, `academic_year_id`, `code`, `name`, `starts_at`, `ends_at`, `status`, `current_flag` | 学年内编号与名称唯一，状态及窗口索引，同租户当前学期至多一个 |
| `edu_course` | `id`, `college_id`, `code`, `name`, `cover_resource_id?`, `description?`, `category_code?`, `visibility`, `status` | `college_id,code` 唯一，`college_id,status,category_code` |
| `edu_course_favorite` | `id`, `course_id`, `user_id` | `user_id,course_id` 唯一 |
| `edu_course_member` | `id`, `course_id`, `user_id`, `identity`, `status` | `course_id,user_id` 唯一，`user_id,status` |
| `edu_course_offering` | `id`, `course_id`, `semester_id`, `code`, `status` | `course_id,semester_id,code` 唯一，`semester_id,status` |
| `edu_teaching_class` | `id`, `offering_id`, `code`, `name`, `status` | `offering_id,code` 唯一，`offering_id,status` |
| `edu_teaching_class_member` | `id`, `class_id`, `user_id`, `identity`, `status`, `joined_at`, `left_at?` | `class_id,user_id` 唯一，`user_id,status`；历次加入和移除进入成员历史 |
| `edu_teaching_class_adjustment` | 源班、目标班、操作、原因、涉及人数及目标班已有成员人数 | 两班使用租户复合外键。成员明细以 `edu_teaching_class_member_history.adjustment_id` 关联批次。 |
| `edu_member_history` | `id`, `member_kind`, `member_id`, `event_kind`, `effective_at`, `reason?` | `member_kind,member_id,effective_at` |
| `edu_course_invitation` / `edu_join_application` | 邀请保存 `class_id`, `code_digest`, `expires_at`, `use_limit`, `used_count`, `status`。申请保存 `class_id`, `user_id`, `invitation_id?`, `status`, `reviewed_at?`, `reviewer_id?` | 邀请摘要唯一；申请按 `class_id,status` 查找，限制同一用户在同班的待处理记录 |
| `edu_scope_assignment` | `id`, `role_id`, `permission`, `academic_year_id`（0 表示当前租户）, `expires_at?`, `revoked_at?` | 租户内同角色、操作、学年的未撤销授权唯一。业务资源范围和授权链以后续迁移承载。 |
| `edu_org_scope_assignment` | `id`, `role_id`, `permission`, `college_id`（0 表示当前租户）, `expires_at?`, `revoked_at?` | 租户内同角色、操作、学院的未撤销授权唯一 |
| `edu_resource_grant` | `id`, `user_id`, `permission`, `scope_kind`, `scope_id?`, `starts_at?`, `ends_at?`, `status`, `delegable`, `source_grant_kind?`, `source_grant_id?` | 用户、权限、生效时间可检索；增删写授权流水 |
| `edu_import_batch` | `id`, `owner_user_id`, `kind`, `college_id`, `unit_id?`, `create_accounts`, `status`, `source_digest`, `rows_json?`, `row_count`, `created_accounts`, `expires_at`, `applied_at?` | `tenant_id,owner_user_id,deleted,id` 查询操作人批次，`expires_at,status` 检索到期记录 |
| `edu_resource_library` / `edu_resource_entry` | 个人或课程库、目录树、文件元数据与私有内容键 | 库在租户、类别、账号或课程内唯一。目录复合外键限定同库，未删除的同级名称唯一。正文复用 `infra_file_content`，引用共享不可变正文。 |
| `edu_chapter` / `edu_chapter_release` / `edu_chapter_target` | 章节层级、草稿内容块、已发布快照、各教学班的可见版本和时间窗口 | 章节父子限定同租户同课程。每班章节指向一个发布快照，历史版本保留。 |
| `edu_learning_record` | 教学班、章节、发布版、学员、最近打开及完成时间 | 同租户、教学班、发布版和学员只生成一条进度记录。 |
| `edu_announcement` / `edu_announcement_target` / `edu_announcement_read` | 公告草稿、班级发布版本、发布时间、置顶和撤回状态、个人阅读时间 | 班级发布版本不可变。每个班级发布版本与阅读者只生成一条已读记录。 |
| `edu_standard_course` | 学校标准课程、自动编号、类别、学分、参考总课时及状态 | 学校租户内编号唯一。学校标准课程和教师课程空间独立。后续学期任务在独立实体上引用标准课程。 |

## 后续域逻辑表与关键约束

| 数据域 | 候选表与关键关系 |
| --- | --- |
| 内容及文件 | 课程章节内容块以有序 JSON 保存于章节草稿及发布快照。后续任务等业务的文件引用随各自实体建模。 |
| 任务 | `edu_task_template`（课程、类型），`edu_task_publish`（模板、班、快照版本、窗口、状态），`edu_task_target`（发布、目标类型及对象唯一），`edu_task_completion`（发布、实际参与者唯一），按班、时间、状态建索引。 |
| 作业实验 | `edu_homework`、`edu_experiment` 及 `edu_experiment_step` 维护模板专有字段。`edu_submission` 标识发布目标及实际提交主体，防止重复根记录。`edu_submission_version` 对根记录与版本编号唯一，`edu_step_submission` 对提交版本及步骤唯一，`edu_grading` 和 `edu_step_grading` 指向实际提交版本、规则及评分人。 |
| 课堂 | `edu_activity`（班、活动类型、窗口、状态），`edu_activity_participant`（活动、用户、动作轮次唯一），`edu_activity_response` 保存票选/问卷等的受控结构及提交结果。 |
| 题库考试 | `edu_question_bank`、`edu_question`、`edu_question_version`、`edu_paper`、`edu_paper_item`、`edu_exam`、`edu_exam_attempt`、`edu_exam_answer`、`edu_exam_grading`。版本唯一，尝试按考试、用户、次序唯一，答题项按尝试和快照题唯一。答案在学员响应层隔离。 |
| 成绩与学情 | `edu_grade_item`（来源、发布目标、学生、来源版本唯一），`edu_grade_rule` 和 `edu_grade_rule_item`（开课、版本与权重），`edu_grade_batch`、`edu_grade_record`（批次及学生唯一），`edu_grade_change_log`（原值、新值、理由和操作者）。学情初期从授权后真实数据聚合，按测量结果决定统计表。 |
| 协作归档 | `edu_discussion`、`edu_discussion_reply`、`edu_discussion_reaction`、`edu_discussion_report`，`edu_group`、`edu_group_member`，`edu_notification`、`edu_notification_read`（事件键与收件人去重），`edu_archive_log`（操作、资源、归档版本、审计）。 |

可编辑主数据沿用现有创建、更新时间及操作者约定。状态字段显式初始化，历史版本、提交、成绩和审计记录追加保存。关系通过项目支持的数据库约束与应用事务共同维护，针对 RuoYi 基础表的关联执行存在及有效性校验。默认按引用保护历史，逻辑删除、外键及空值唯一策略以实际数据库定稿。预留 JSON 用于版本化、结构明确且无需多条件检索的快照或配置，检索关键字段保留关系列。

当前迁移 `sql/mysql/education/V001__academic_calendar_and_scope.sql` 建立 `edu_academic_year`、`edu_semester` 和 `edu_scope_assignment`。同一租户内学年名称、编码唯一，学期名称、编码在学年内唯一。学期通过租户和学年复合外键确定父级，生成列唯一索引确保一个租户至多一个当前学期。归档保留编号和名称，授权撤销保留旧记录并释放有效授权键。菜单、权限和日历状态字典只插入缺失项，使用自动生成主键，租户套餐通过现有后台另行授权。迁移按版本串行运行，测试夹具由专用验证库的真实接口独立建立。

`V002__teaching_organization.sql` 建立教学组织四张业务表和学院范围授权表。复合外键保证教研室父级、专业和行政班与租户一致，行政班学院取自专业并受复合外键约束。年级为租户共享数据。停用保留编号、关联与历史，有效下级存在时拒绝停用。

`V003__teaching_profiles.sql` 建立档案和变更历史，行政班归属通过租户、学院和班级复合外键约束。历史与建档、变更归属及状态在同一事务保存，快照保留当时的组织名称。有效教师和在读学生参与组织停用依赖校验。

`V004__education_excel.sql` 建立 Excel 批次和动态菜单。批次记录工作簿摘要及验证后的行，错误批次仅保留行号和业务错误。确认时为批次加锁，归属校验、建档、所需系统账号及完成状态在同一事务中提交。完成批次移除暂存行并保留计数。

`V005__platform_navigation_and_brand.sql` 在现有系统参数表和菜单表中登记品牌及管理导航。配置键以 `edu.brand.` 开头，菜单搬移保留原 ID 和权限值。迁移为持有实际子菜单的原角色及套餐补充所需目录关系。

`V006__course_catalog_and_team.sql` 以租户、学院和课程编号约束课程唯一性。团队成员按课程和账号唯一，收藏按账号和课程唯一。课程复制写入新课程，封面保留共享文件引用。

`V007__course_offerings_and_teaching_classes.sql` 以租户复合外键连接课程、学期、开课和教学班。每个班级的同一学生账号最多一个当前关系。名单另存加入时的行政班及追加式变更历史。

`V008__class_invitations_and_learning.sql` 持久化邀请码摘要及限额，确认与审批以教学班为单位串行更新。同一账号对同一教学班至多一个待处理申请。

`V015__semester_teaching_tasks.sql` 建立学期教学任务、教师分配关系和修订历史。教学任务按租户、学期、学校标准课程和行政班唯一，关联单独的开课负责组织。任课教师按任务内顺序保存，首位为主讲。每次修改和状态变更锁定任务并核对修订号，同一事务追加包含当时归属、教师和计划课时的 JSON 快照。已审核记录保持只读，后续发布和调整使用单独的业务动作。
