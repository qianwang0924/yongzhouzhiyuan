CREATE TABLE IF NOT EXISTS edu_standard_course (
 id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL,
 code varchar(32) NOT NULL, name varchar(120) NOT NULL, category varchar(60) DEFAULT NULL,
 credits decimal(4,1) DEFAULT NULL, reference_hours int DEFAULT NULL, status tinyint NOT NULL DEFAULT 0,
 creator varchar(64) DEFAULT '', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updater varchar(64) DEFAULT '', update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted bit(1) NOT NULL DEFAULT b'0',
 PRIMARY KEY(id), UNIQUE KEY uk_edu_standard_tenant_id(tenant_id,id), UNIQUE KEY uk_edu_standard_code(tenant_id,code),
 KEY idx_edu_standard_catalog(tenant_id,deleted,status,name),
 CHECK(status IN (0,1)), CHECK(reference_hours IS NULL OR reference_hours BETWEEN 0 AND 9999)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

START TRANSACTION;
SET @edu_course_parent=(SELECT MIN(id) FROM system_menu WHERE parent_id=0 AND path='/courses' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id,path,icon,component,component_name,keep_alive)
SELECT '学校标准课程','edu:standard-course:query',2,20,@edu_course_parent,'standard','ep:collection-tag',
       'edu/standardCourses/index','EduStandardCourse',b'0'
WHERE @edu_course_parent IS NOT NULL AND NOT EXISTS(
  SELECT 1 FROM system_menu WHERE permission='edu:standard-course:query' AND deleted=b'0');
SET @edu_standard_parent=(SELECT MIN(id) FROM system_menu WHERE permission='edu:standard-course:query' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT '维护学校标准课程','edu:standard-course:edit',3,0,@edu_standard_parent
WHERE @edu_standard_parent IS NOT NULL AND NOT EXISTS(
  SELECT 1 FROM system_menu WHERE permission='edu:standard-course:edit' AND deleted=b'0');
COMMIT;
