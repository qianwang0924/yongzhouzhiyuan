CREATE TABLE IF NOT EXISTS edu_teaching_class_adjustment (
 id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL,
 source_class_id bigint NOT NULL, target_class_id bigint NOT NULL,
 operation varchar(10) NOT NULL, reason varchar(240) NOT NULL,
 moved_count int NOT NULL, duplicate_count int NOT NULL,
 creator varchar(64) DEFAULT '', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updater varchar(64) DEFAULT '', update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted bit(1) NOT NULL DEFAULT b'0',
 PRIMARY KEY(id), UNIQUE KEY uk_edu_adjustment_tenant_id(tenant_id,id),
 KEY idx_edu_adjustment_source(tenant_id,source_class_id,deleted,id),
 KEY idx_edu_adjustment_target(tenant_id,target_class_id,deleted,id),
 CONSTRAINT fk_edu_adjustment_source FOREIGN KEY(tenant_id,source_class_id) REFERENCES edu_teaching_class(tenant_id,id),
 CONSTRAINT fk_edu_adjustment_target FOREIGN KEY(tenant_id,target_class_id) REFERENCES edu_teaching_class(tenant_id,id),
 CHECK(source_class_id <> target_class_id), CHECK(operation IN ('TRANSFER','MERGE')),
 CHECK(moved_count >= 0 AND duplicate_count BETWEEN 0 AND moved_count)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET @add_adjustment = IF(EXISTS(SELECT 1 FROM information_schema.columns
 WHERE table_schema=DATABASE() AND table_name='edu_teaching_class_member_history' AND column_name='adjustment_id'),
 'SELECT 1',
 'ALTER TABLE edu_teaching_class_member_history ADD COLUMN adjustment_id bigint DEFAULT NULL,
  ADD CONSTRAINT fk_edu_member_event_adjustment FOREIGN KEY(tenant_id,adjustment_id)
    REFERENCES edu_teaching_class_adjustment(tenant_id,id)');
PREPARE edu_add_adjustment FROM @add_adjustment;
EXECUTE edu_add_adjustment;
DEALLOCATE PREPARE edu_add_adjustment;

START TRANSACTION;
SET @edu_runs=(SELECT MIN(id) FROM system_menu WHERE component='edu/runs/index' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT item.name,item.permission,3,item.sort,@edu_runs
FROM (
 SELECT '调整教学班学生' AS name,'edu:class:transfer' AS permission,13 AS sort
 UNION ALL SELECT '合并教学班','edu:class:merge',14
) item
WHERE @edu_runs IS NOT NULL
AND NOT EXISTS(SELECT 1 FROM system_menu WHERE permission=item.permission AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id,path,icon,component,component_name,keep_alive)
SELECT '教学运行统计','edu:operations:query',2,30,0,'/operations','ep:data-analysis','edu/operations/index','EduOperations',b'0'
WHERE NOT EXISTS (SELECT 1 FROM system_menu WHERE parent_id=0 AND path='/operations' AND deleted=b'0');
COMMIT;
