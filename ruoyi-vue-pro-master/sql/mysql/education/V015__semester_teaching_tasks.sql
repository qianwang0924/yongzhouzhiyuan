CREATE TABLE IF NOT EXISTS edu_teaching_task (
 id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL,
 code varchar(32) NOT NULL, semester_id bigint NOT NULL, standard_course_id bigint NOT NULL,
 unit_id bigint NOT NULL, college_id bigint NOT NULL, admin_class_id bigint NOT NULL,
 weekly_hours int DEFAULT NULL, planned_hours int DEFAULT NULL, start_week int DEFAULT NULL, end_week int DEFAULT NULL,
 remark varchar(500) DEFAULT NULL, status tinyint NOT NULL DEFAULT 0, revision int NOT NULL DEFAULT 1,
 creator varchar(64) DEFAULT '', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updater varchar(64) DEFAULT '', update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted bit(1) NOT NULL DEFAULT b'0',
 PRIMARY KEY(id), UNIQUE KEY uk_edu_task_tenant_id(tenant_id,id), UNIQUE KEY uk_edu_task_code(tenant_id,code),
 UNIQUE KEY uk_edu_task_plan(tenant_id,semester_id,standard_course_id,admin_class_id),
 KEY idx_edu_task_scope(tenant_id,unit_id,semester_id,status),
 CONSTRAINT fk_edu_task_term FOREIGN KEY(tenant_id,semester_id) REFERENCES edu_semester(tenant_id,id),
 CONSTRAINT fk_edu_task_catalog FOREIGN KEY(tenant_id,standard_course_id) REFERENCES edu_standard_course(tenant_id,id),
 CONSTRAINT fk_edu_task_unit FOREIGN KEY(tenant_id,unit_id) REFERENCES edu_org_unit(tenant_id,id),
 CONSTRAINT fk_edu_task_college FOREIGN KEY(tenant_id,college_id) REFERENCES edu_org_unit(tenant_id,id),
 CONSTRAINT fk_edu_task_class FOREIGN KEY(admin_class_id) REFERENCES edu_admin_class(id),
 CHECK(status IN (0,1,2,3)), CHECK(revision > 0),
 CHECK(weekly_hours IS NULL OR weekly_hours BETWEEN 1 AND 168),
 CHECK(planned_hours IS NULL OR planned_hours BETWEEN 1 AND 9999),
 CHECK((start_week IS NULL AND end_week IS NULL) OR
       (start_week IS NOT NULL AND end_week IS NOT NULL AND start_week BETWEEN 1 AND 53 AND end_week BETWEEN start_week AND 53))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS edu_teaching_task_teacher (
 id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL,
 task_id bigint NOT NULL, teacher_id bigint NOT NULL, position int NOT NULL,
 creator varchar(64) DEFAULT '', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updater varchar(64) DEFAULT '', update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted bit(1) NOT NULL DEFAULT b'0',
 PRIMARY KEY(id), UNIQUE KEY uk_edu_task_teacher(tenant_id,task_id,teacher_id),
 UNIQUE KEY uk_edu_task_teacher_order(tenant_id,task_id,position),
 CONSTRAINT fk_edu_task_teacher_parent FOREIGN KEY(tenant_id,task_id) REFERENCES edu_teaching_task(tenant_id,id),
 CONSTRAINT fk_edu_task_teacher_profile FOREIGN KEY(teacher_id) REFERENCES edu_teacher_profile(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS edu_teaching_task_event (
 id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL,
 task_id bigint NOT NULL, unit_id bigint NOT NULL, revision int NOT NULL, action varchar(16) NOT NULL, actor_id bigint NOT NULL,
 reason varchar(300) DEFAULT NULL, snapshot json NOT NULL,
 creator varchar(64) DEFAULT '', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updater varchar(64) DEFAULT '', update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted bit(1) NOT NULL DEFAULT b'0',
 PRIMARY KEY(id), UNIQUE KEY uk_edu_task_revision(tenant_id,task_id,revision),
 CONSTRAINT fk_edu_task_event_parent FOREIGN KEY(tenant_id,task_id) REFERENCES edu_teaching_task(tenant_id,id),
 CONSTRAINT fk_edu_task_event_unit FOREIGN KEY(tenant_id,unit_id) REFERENCES edu_org_unit(tenant_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

START TRANSACTION;
SET @edu_course_parent=(SELECT MIN(id) FROM system_menu WHERE parent_id=0 AND path='/courses' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id,path,icon,component,component_name,keep_alive)
SELECT '学期教学任务','edu:teaching-task:query',2,21,@edu_course_parent,'semester-tasks','ep:calendar',
       'edu/teachingTasks/index','EduTeachingTask',b'0'
WHERE @edu_course_parent IS NOT NULL AND NOT EXISTS(
  SELECT 1 FROM system_menu WHERE permission='edu:teaching-task:query' AND deleted=b'0');
SET @edu_task_menu=(SELECT MIN(id) FROM system_menu WHERE permission='edu:teaching-task:query' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT actions.name,actions.permission,3,actions.sort,@edu_task_menu
FROM (
 SELECT '维护教学任务' AS name,'edu:teaching-task:edit' AS permission,1 AS sort UNION ALL
 SELECT '提交教学任务','edu:teaching-task:submit',2 UNION ALL
 SELECT '审核教学任务','edu:teaching-task:review',3 UNION ALL
 SELECT '导出教学任务','edu:teaching-task:export',4
) actions
WHERE @edu_task_menu IS NOT NULL AND NOT EXISTS(
 SELECT 1 FROM system_menu WHERE permission=actions.permission AND deleted=b'0');
COMMIT;
