CREATE TABLE IF NOT EXISTS edu_course (
 id bigint NOT NULL AUTO_INCREMENT,
 college_id bigint NOT NULL, major_id bigint DEFAULT NULL,
 code varchar(32) NOT NULL, name varchar(120) NOT NULL, owner_id bigint NOT NULL,
 cover_url varchar(500) DEFAULT NULL, description varchar(4000) DEFAULT NULL, category varchar(40) DEFAULT NULL,
 credits decimal(4,1) DEFAULT NULL, hours smallint DEFAULT NULL, tags varchar(150) DEFAULT NULL,
 status tinyint NOT NULL DEFAULT 0,
 creator varchar(64) DEFAULT '', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updater varchar(64) DEFAULT '', update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted bit(1) NOT NULL DEFAULT b'0', tenant_id bigint NOT NULL,
 PRIMARY KEY (id), UNIQUE KEY uk_edu_course_tenant_id (tenant_id,id),
 UNIQUE KEY uk_edu_course_code (tenant_id,college_id,code),
 KEY idx_edu_course_owner (tenant_id,owner_id,status,deleted),
 KEY idx_edu_course_scope (tenant_id,college_id,status,deleted),
 CONSTRAINT fk_edu_course_college FOREIGN KEY (tenant_id,college_id) REFERENCES edu_org_unit (tenant_id,id),
 CONSTRAINT fk_edu_course_major FOREIGN KEY (tenant_id,college_id,major_id) REFERENCES edu_major (tenant_id,college_id,id),
 CHECK (status IN (0,1,2))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS edu_course_member (
 id bigint NOT NULL AUTO_INCREMENT,
 course_id bigint NOT NULL, user_id bigint NOT NULL, identity varchar(20) NOT NULL, status tinyint NOT NULL DEFAULT 0,
 creator varchar(64) DEFAULT '', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updater varchar(64) DEFAULT '', update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted bit(1) NOT NULL DEFAULT b'0', tenant_id bigint NOT NULL,
 PRIMARY KEY (id), UNIQUE KEY uk_edu_course_member (tenant_id,course_id,user_id),
 KEY idx_edu_course_member_account (tenant_id,user_id,status,deleted),
 CONSTRAINT fk_edu_course_member_course FOREIGN KEY (tenant_id,course_id) REFERENCES edu_course (tenant_id,id),
 CHECK (identity IN ('CONTRIBUTOR','INSTRUCTOR','ASSISTANT')), CHECK (status IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS edu_course_favorite (
 id bigint NOT NULL AUTO_INCREMENT, course_id bigint NOT NULL, user_id bigint NOT NULL,
 active bit(1) NOT NULL DEFAULT b'1',
 creator varchar(64) DEFAULT '', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updater varchar(64) DEFAULT '', update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted bit(1) NOT NULL DEFAULT b'0', tenant_id bigint NOT NULL,
 PRIMARY KEY (id), UNIQUE KEY uk_edu_course_favorite (tenant_id,user_id,course_id),
 CONSTRAINT fk_edu_course_favorite_course FOREIGN KEY (tenant_id,course_id) REFERENCES edu_course (tenant_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

START TRANSACTION;
INSERT INTO system_menu (name,type,sort,parent_id,path,icon,always_show)
SELECT '课程监管',1,20,0,'/courses','ep:collection',b'1'
WHERE NOT EXISTS (SELECT 1 FROM system_menu WHERE parent_id=0 AND path='/courses' AND deleted=b'0');
SET @course_root = (SELECT MIN(id) FROM system_menu WHERE parent_id=0 AND path='/courses' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id,path,icon,component,component_name,keep_alive)
SELECT '全部课程','edu:course:list',2,0,@course_root,'manage','ep:reading','edu/courses/index','EduCourseAdmin',b'0'
WHERE NOT EXISTS (SELECT 1 FROM system_menu WHERE parent_id=@course_root AND path='manage' AND deleted=b'0');
SET @course_list = (SELECT MIN(id) FROM system_menu WHERE parent_id=@course_root AND path='manage' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT action.name,action.permission,3,action.sort,@course_list
FROM (
 SELECT '查看课程' name,'edu:course:query' permission,1 sort
 UNION ALL SELECT '创建课程','edu:course:add',2
 UNION ALL SELECT '修改课程','edu:course:edit',3
 UNION ALL SELECT '复制课程','edu:course:copy',4
 UNION ALL SELECT '归档课程','edu:course:archive',5
 UNION ALL SELECT '管理课程团队','edu:course:team',6
 UNION ALL SELECT '收藏课程','edu:course:favorite',7
) action WHERE @course_list IS NOT NULL
AND NOT EXISTS (SELECT 1 FROM system_menu where permission=action.permission AND deleted=b'0');

INSERT INTO system_menu (name,permission,type,sort,parent_id,path,icon,component,component_name,keep_alive)
SELECT '教学工作台','edu:workspace:teaching',2,90,0,'/teaching','ep:reading','edu/teaching/index','EduTeaching',b'0'
WHERE NOT EXISTS (SELECT 1 FROM system_menu WHERE parent_id=0 AND path='/teaching' AND deleted=b'0');
COMMIT;
