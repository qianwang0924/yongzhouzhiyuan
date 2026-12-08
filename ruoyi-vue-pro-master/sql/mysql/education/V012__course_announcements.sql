CREATE TABLE IF NOT EXISTS edu_announcement (
 id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL, course_id bigint NOT NULL,
 title varchar(140) NOT NULL, body text NOT NULL, pinned bit(1) NOT NULL DEFAULT b'0',
 release_number int NOT NULL DEFAULT 0,
 creator varchar(64) DEFAULT '', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updater varchar(64) DEFAULT '', update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted bit(1) NOT NULL DEFAULT b'0',
 PRIMARY KEY(id), UNIQUE KEY uk_edu_announce_tenant(tenant_id,id),
 KEY idx_edu_announce_course(tenant_id,course_id,deleted,id),
 CONSTRAINT fk_edu_announce_course FOREIGN KEY(tenant_id,course_id) REFERENCES edu_course(tenant_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS edu_announcement_target (
 id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL, announcement_id bigint NOT NULL, class_id bigint NOT NULL,
 version int NOT NULL, title varchar(140) NOT NULL, body text NOT NULL, pinned bit(1) NOT NULL DEFAULT b'0',
 publish_at datetime NOT NULL, withdrawn bit(1) NOT NULL DEFAULT b'0',
 creator varchar(64) DEFAULT '', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updater varchar(64) DEFAULT '', update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted bit(1) NOT NULL DEFAULT b'0',
 PRIMARY KEY(id), UNIQUE KEY uk_edu_announce_target_tenant(tenant_id,id),
 UNIQUE KEY uk_edu_announce_target_version(tenant_id,announcement_id,class_id,version),
 KEY idx_edu_announce_target_class(tenant_id,class_id,withdrawn,deleted,publish_at),
 CONSTRAINT fk_edu_announce_target_announcement FOREIGN KEY(tenant_id,announcement_id) REFERENCES edu_announcement(tenant_id,id),
 CONSTRAINT fk_edu_announce_target_class FOREIGN KEY(tenant_id,class_id) REFERENCES edu_teaching_class(tenant_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS edu_announcement_read (
 id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL, target_id bigint NOT NULL,
 user_id bigint NOT NULL, read_at datetime NOT NULL,
 creator varchar(64) DEFAULT '', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updater varchar(64) DEFAULT '', update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted bit(1) NOT NULL DEFAULT b'0',
 PRIMARY KEY(id), UNIQUE KEY uk_edu_announce_read(tenant_id,target_id,user_id),
 KEY idx_edu_announce_reader(tenant_id,user_id,deleted,target_id),
 CONSTRAINT fk_edu_announce_read_target FOREIGN KEY(tenant_id,target_id) REFERENCES edu_announcement_target(tenant_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

START TRANSACTION;
SET @edu_courses=(SELECT MIN(id) FROM system_menu WHERE component='edu/courses/index' AND deleted=b'0');
SET @edu_learning=(SELECT MIN(id) FROM system_menu WHERE component='edu/learning/index' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT item.name,item.permission,3,item.sort,@edu_courses
FROM (
 SELECT '查看课程公告' AS name,'edu:announcement:query' AS permission,32 AS sort
 UNION ALL SELECT '编辑课程公告','edu:announcement:edit',33
 UNION ALL SELECT '按教学班发布公告','edu:announcement:publish',34
 UNION ALL SELECT '查看公告阅读情况','edu:announcement:stats',35
) item WHERE @edu_courses IS NOT NULL
AND NOT EXISTS(SELECT 1 FROM system_menu WHERE permission=item.permission AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT '阅读本人课程公告','edu:announcement:read',3,2,@edu_learning
WHERE @edu_learning IS NOT NULL
AND NOT EXISTS(SELECT 1 FROM system_menu WHERE permission='edu:announcement:read' AND deleted=b'0');
COMMIT;
