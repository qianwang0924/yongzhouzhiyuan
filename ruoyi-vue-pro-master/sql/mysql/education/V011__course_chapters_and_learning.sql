CREATE TABLE IF NOT EXISTS edu_chapter (
 id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL, course_id bigint NOT NULL,
 parent_id bigint DEFAULT NULL, sort_order int NOT NULL, title varchar(140) NOT NULL,
 blocks_json mediumtext NOT NULL, release_number int NOT NULL DEFAULT 0,
 creator varchar(64) DEFAULT '', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updater varchar(64) DEFAULT '', update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted bit(1) NOT NULL DEFAULT b'0',
 PRIMARY KEY(id),
 UNIQUE KEY uk_edu_chapter_course(tenant_id,course_id,id),
 UNIQUE KEY uk_edu_chapter_tenant(tenant_id,id),
 KEY idx_edu_chapter_tree(tenant_id,course_id,parent_id,deleted,sort_order),
 CONSTRAINT fk_edu_chapter_course FOREIGN KEY(tenant_id,course_id) REFERENCES edu_course(tenant_id,id),
 CONSTRAINT fk_edu_chapter_parent FOREIGN KEY(tenant_id,course_id,parent_id) REFERENCES edu_chapter(tenant_id,course_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS edu_chapter_release (
 id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL,
 chapter_id bigint NOT NULL, course_id bigint NOT NULL, version int NOT NULL,
 parent_id bigint DEFAULT NULL, sort_order int NOT NULL, title varchar(140) NOT NULL, blocks_json mediumtext NOT NULL,
 creator varchar(64) DEFAULT '', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updater varchar(64) DEFAULT '', update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted bit(1) NOT NULL DEFAULT b'0',
 PRIMARY KEY(id), UNIQUE KEY uk_edu_release_version(tenant_id,chapter_id,version),
 UNIQUE KEY uk_edu_release_chapter(tenant_id,chapter_id,id),
 CONSTRAINT fk_edu_release_chapter FOREIGN KEY(tenant_id,course_id,chapter_id) REFERENCES edu_chapter(tenant_id,course_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS edu_chapter_target (
 id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL, chapter_id bigint NOT NULL,
 class_id bigint NOT NULL, release_id bigint NOT NULL,
 opens_at datetime DEFAULT NULL, closes_at datetime DEFAULT NULL, active bit(1) NOT NULL DEFAULT b'1',
 creator varchar(64) DEFAULT '', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updater varchar(64) DEFAULT '', update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted bit(1) NOT NULL DEFAULT b'0',
 PRIMARY KEY(id), UNIQUE KEY uk_edu_target_class(tenant_id,class_id,chapter_id),
 KEY idx_edu_target_chapter(tenant_id,chapter_id,active,deleted),
 CONSTRAINT fk_edu_target_class FOREIGN KEY(tenant_id,class_id) REFERENCES edu_teaching_class(tenant_id,id),
 CONSTRAINT fk_edu_target_release FOREIGN KEY(tenant_id,chapter_id,release_id)
    REFERENCES edu_chapter_release(tenant_id,chapter_id,id),
 CHECK(opens_at IS NULL OR closes_at IS NULL OR opens_at < closes_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS edu_learning_record (
 id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL, chapter_id bigint NOT NULL,
 class_id bigint NOT NULL, release_id bigint NOT NULL, user_id bigint NOT NULL,
 last_opened_at datetime NOT NULL, completed_at datetime DEFAULT NULL,
 creator varchar(64) DEFAULT '', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updater varchar(64) DEFAULT '', update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted bit(1) NOT NULL DEFAULT b'0',
 PRIMARY KEY(id), UNIQUE KEY uk_edu_learning_record(tenant_id,class_id,release_id,user_id),
 KEY idx_edu_learning_class(tenant_id,class_id,deleted,last_opened_at),
 CONSTRAINT fk_edu_learning_class FOREIGN KEY(tenant_id,class_id) REFERENCES edu_teaching_class(tenant_id,id),
 CONSTRAINT fk_edu_learning_release FOREIGN KEY(tenant_id,chapter_id,release_id)
    REFERENCES edu_chapter_release(tenant_id,chapter_id,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

START TRANSACTION;
SET @edu_courses=(SELECT MIN(id) FROM system_menu WHERE component='edu/courses/index' AND deleted=b'0');
SET @edu_learning=(SELECT MIN(id) FROM system_menu WHERE component='edu/learning/index' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT item.name,item.permission,3,item.sort,@edu_courses
FROM (
 SELECT '查看课程章节' AS name,'edu:chapter:query' AS permission,28 AS sort
 UNION ALL SELECT '建设课程章节','edu:chapter:edit',29
 UNION ALL SELECT '按教学班发布章节','edu:chapter:publish',30
 UNION ALL SELECT '查看教学班学习记录','edu:chapter:progress',31
) item WHERE @edu_courses IS NOT NULL
AND NOT EXISTS(SELECT 1 FROM system_menu WHERE permission=item.permission AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT '在线学习课程章节','edu:chapter:learn',3,1,@edu_learning
WHERE @edu_learning IS NOT NULL
AND NOT EXISTS(SELECT 1 FROM system_menu WHERE permission='edu:chapter:learn' AND deleted=b'0');
COMMIT;
