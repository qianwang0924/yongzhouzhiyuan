CREATE TABLE IF NOT EXISTS edu_resource_library (
 id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL,
 kind varchar(10) NOT NULL, scope_id bigint NOT NULL,
 creator varchar(64) DEFAULT '', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updater varchar(64) DEFAULT '', update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted bit(1) NOT NULL DEFAULT b'0',
 PRIMARY KEY(id), UNIQUE KEY uk_edu_library_scope(tenant_id,kind,scope_id),
 UNIQUE KEY uk_edu_library_tenant_id(tenant_id,id),
 CHECK(kind IN ('PERSONAL','COURSE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS edu_resource_entry (
 id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL,
 library_id bigint NOT NULL, parent_id bigint DEFAULT NULL,
 folder bit(1) NOT NULL DEFAULT b'0', name varchar(180) NOT NULL,
 storage_key varchar(80) DEFAULT NULL, media_type varchar(120) DEFAULT NULL, size_bytes bigint DEFAULT NULL,
 creator varchar(64) DEFAULT '', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updater varchar(64) DEFAULT '', update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted bit(1) NOT NULL DEFAULT b'0',
 parent_slot bigint GENERATED ALWAYS AS (COALESCE(parent_id, 0)) STORED,
 live_slot tinyint GENERATED ALWAYS AS (CASE WHEN deleted=b'0' THEN 1 END) STORED,
 PRIMARY KEY(id), UNIQUE KEY uk_edu_resource_library_id(tenant_id,library_id,id),
 UNIQUE KEY uk_edu_resource_name(tenant_id,library_id,parent_slot,name,live_slot),
 KEY idx_edu_resource_library(tenant_id,library_id,parent_id,deleted,folder,id),
 CONSTRAINT fk_edu_resource_library FOREIGN KEY(tenant_id,library_id) REFERENCES edu_resource_library(tenant_id,id),
 CONSTRAINT fk_edu_resource_parent FOREIGN KEY(tenant_id,library_id,parent_id)
    REFERENCES edu_resource_entry(tenant_id,library_id,id),
 CHECK((folder=b'1' AND storage_key IS NULL AND size_bytes IS NULL) OR
       (folder=b'0' AND storage_key IS NOT NULL AND size_bytes > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

START TRANSACTION;
SET @edu_teaching=(SELECT MIN(id) FROM system_menu WHERE component='edu/teaching/index' AND deleted=b'0');
SET @edu_courses=(SELECT MIN(id) FROM system_menu WHERE component='edu/courses/index' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT '个人教学资源库','edu:resource:personal',3,7,@edu_teaching FROM DUAL
WHERE @edu_teaching IS NOT NULL
AND NOT EXISTS(SELECT 1 FROM system_menu WHERE permission='edu:resource:personal' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT item.name,item.permission,3,item.sort,@edu_courses
FROM (
 SELECT '查看课程资源库' AS name,'edu:course:resources' AS permission,26 AS sort
 UNION ALL SELECT '管理课程资源库','edu:course:resources-edit',27
) item WHERE @edu_courses IS NOT NULL
AND NOT EXISTS(SELECT 1 FROM system_menu WHERE permission=item.permission AND deleted=b'0');
COMMIT;
