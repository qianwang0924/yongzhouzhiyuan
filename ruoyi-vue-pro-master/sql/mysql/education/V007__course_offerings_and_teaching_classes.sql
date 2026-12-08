SET @edu_semester_tenant_idx = IF(EXISTS (
 SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE() AND table_name='edu_semester'
 AND index_name='uk_edu_semester_tenant_id'
), 'DO 0', 'ALTER TABLE edu_semester ADD UNIQUE KEY uk_edu_semester_tenant_id (tenant_id,id)');
PREPARE edu_sem_idx FROM @edu_semester_tenant_idx;
EXECUTE edu_sem_idx;
DEALLOCATE PREPARE edu_sem_idx;

CREATE TABLE IF NOT EXISTS edu_course_offering (
 id bigint NOT NULL AUTO_INCREMENT, course_id bigint NOT NULL, semester_id bigint NOT NULL, owner_id bigint NOT NULL,
 code varchar(32) NOT NULL, name varchar(120) NOT NULL, starts_at date NOT NULL, ends_at date NOT NULL,
 status tinyint NOT NULL DEFAULT 1,
 creator varchar(64) DEFAULT '', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updater varchar(64) DEFAULT '', update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted bit(1) NOT NULL DEFAULT b'0', tenant_id bigint NOT NULL,
 PRIMARY KEY(id), UNIQUE KEY uk_edu_offering_tenant_id(tenant_id,id),
 UNIQUE KEY uk_edu_offering_code(tenant_id,course_id,semester_id,code),
 KEY idx_edu_offering_semester(tenant_id,semester_id,status,deleted),
 CONSTRAINT fk_edu_offering_course FOREIGN KEY(tenant_id,course_id) REFERENCES edu_course(tenant_id,id),
 CONSTRAINT fk_edu_offering_semester FOREIGN KEY(tenant_id,semester_id) REFERENCES edu_semester(tenant_id,id),
 CHECK (status IN (0,1,2,3)), CHECK (starts_at <= ends_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS edu_teaching_class (
 id bigint NOT NULL AUTO_INCREMENT, offering_id bigint NOT NULL,
 code varchar(32) NOT NULL, name varchar(120) NOT NULL, teacher_id bigint NOT NULL, assistant_id bigint DEFAULT NULL,
 capacity int NOT NULL, status tinyint NOT NULL DEFAULT 0,
 creator varchar(64) DEFAULT '', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updater varchar(64) DEFAULT '', update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted bit(1) NOT NULL DEFAULT b'0', tenant_id bigint NOT NULL,
 PRIMARY KEY(id), UNIQUE KEY uk_edu_teaching_class_tenant_id(tenant_id,id),
 UNIQUE KEY uk_edu_teaching_class_code(tenant_id,offering_id,code),
 KEY idx_edu_class_teacher(tenant_id,teacher_id,status,deleted), KEY idx_edu_class_assistant(tenant_id,assistant_id,status,deleted),
 CONSTRAINT fk_edu_teaching_class_offering FOREIGN KEY(tenant_id,offering_id) REFERENCES edu_course_offering(tenant_id,id),
 CHECK (status IN (0,1,2)), CHECK (capacity BETWEEN 1 AND 10000)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS edu_teaching_class_member (
 id bigint NOT NULL AUTO_INCREMENT, teaching_class_id bigint NOT NULL, user_id bigint NOT NULL,
 student_id bigint NOT NULL, admin_class_id bigint NOT NULL, status tinyint NOT NULL DEFAULT 0,
 join_method varchar(16) NOT NULL, joined_at datetime NOT NULL,
 creator varchar(64) DEFAULT '', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updater varchar(64) DEFAULT '', update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted bit(1) NOT NULL DEFAULT b'0', tenant_id bigint NOT NULL,
 PRIMARY KEY(id), UNIQUE KEY uk_edu_teaching_member(tenant_id,teaching_class_id,user_id),
 KEY idx_edu_teaching_member_student(tenant_id,user_id,status,deleted),
 CONSTRAINT fk_edu_teaching_member_class FOREIGN KEY(tenant_id,teaching_class_id) REFERENCES edu_teaching_class(tenant_id,id),
 CHECK(status IN (0,1)), CHECK(join_method IN ('ADMIN_CLASS','MANUAL','INVITE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS edu_teaching_class_member_history (
 id bigint NOT NULL AUTO_INCREMENT, teaching_class_id bigint NOT NULL, user_id bigint NOT NULL,
 action varchar(10) NOT NULL, method varchar(16) NOT NULL,
 creator varchar(64) DEFAULT '', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updater varchar(64) DEFAULT '', update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted bit(1) NOT NULL DEFAULT b'0', tenant_id bigint NOT NULL,
 PRIMARY KEY(id), KEY idx_edu_teaching_member_history(tenant_id,teaching_class_id,user_id,id),
 CONSTRAINT fk_edu_teaching_history_class FOREIGN KEY(tenant_id,teaching_class_id) REFERENCES edu_teaching_class(tenant_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

START TRANSACTION;
SET @edu_runs_root=(SELECT MIN(id) FROM system_menu WHERE parent_id=0 AND path='/courses' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id,path,icon,component,component_name,keep_alive)
SELECT '开课与教学班','edu:offering:list',2,10,@edu_runs_root,'operations','ep:calendar','edu/runs/index','EduRuns',b'0'
WHERE @edu_runs_root IS NOT NULL AND NOT EXISTS (
 SELECT 1 FROM system_menu WHERE parent_id=@edu_runs_root AND path='operations' AND deleted=b'0');
SET @edu_runs=(SELECT MIN(id) FROM system_menu WHERE parent_id=@edu_runs_root AND path='operations' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT a.name,a.permission,3,a.seq,@edu_runs
FROM (
 SELECT '维护开课' name,'edu:offering:edit' permission,1 seq
 UNION ALL SELECT '发布、结束与归档开课','edu:offering:state',2
 UNION ALL SELECT '查询教学班','edu:class:list',3
 UNION ALL SELECT '维护教学班','edu:class:edit',4
 UNION ALL SELECT '查看教学班名单','edu:class:members',5
 UNION ALL SELECT '导入及移除教学班成员','edu:class:roster',6
 UNION ALL SELECT '导出教学班名单','edu:class:export',7
) a WHERE @edu_runs IS NOT NULL
AND NOT EXISTS(SELECT 1 FROM system_menu WHERE permission=a.permission AND deleted=b'0');
COMMIT;
