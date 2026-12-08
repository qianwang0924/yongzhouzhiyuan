CREATE TABLE IF NOT EXISTS edu_course_invitation (
 id bigint NOT NULL AUTO_INCREMENT, teaching_class_id bigint NOT NULL, code_digest char(64) NOT NULL,
 expires_at datetime NOT NULL, use_limit int NOT NULL, used_count int NOT NULL DEFAULT 0,
 approval_required bit(1) NOT NULL DEFAULT b'0', status tinyint NOT NULL DEFAULT 0,
 creator varchar(64) DEFAULT '', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updater varchar(64) DEFAULT '', update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted bit(1) NOT NULL DEFAULT b'0', tenant_id bigint NOT NULL,
 PRIMARY KEY(id), UNIQUE KEY uk_edu_invitation_tenant_id(tenant_id,id),
 UNIQUE KEY uk_edu_invitation_digest(tenant_id,code_digest),
 KEY idx_edu_invitation_class(tenant_id,teaching_class_id,status,deleted),
 CONSTRAINT fk_edu_invitation_class FOREIGN KEY(tenant_id,teaching_class_id) REFERENCES edu_teaching_class(tenant_id,id),
 CHECK (status IN (0,1)), CHECK(use_limit > 0 AND used_count >= 0 AND used_count <= use_limit)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS edu_join_application (
 id bigint NOT NULL AUTO_INCREMENT, teaching_class_id bigint NOT NULL, invitation_id bigint NOT NULL, user_id bigint NOT NULL,
 status tinyint NOT NULL DEFAULT 0, decided_by bigint DEFAULT NULL, decided_at datetime DEFAULT NULL,
 creator varchar(64) DEFAULT '', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
 updater varchar(64) DEFAULT '', update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
 deleted bit(1) NOT NULL DEFAULT b'0', tenant_id bigint NOT NULL,
 pending_slot tinyint GENERATED ALWAYS AS (CASE WHEN status=0 AND deleted=b'0' THEN 1 END) STORED,
 PRIMARY KEY(id), UNIQUE KEY uk_edu_join_pending(tenant_id,teaching_class_id,user_id,pending_slot),
 KEY idx_edu_join_person(tenant_id,user_id,deleted,id),
 KEY idx_edu_join_queue(tenant_id,teaching_class_id,status,deleted,id),
 CONSTRAINT fk_edu_join_class FOREIGN KEY(tenant_id,teaching_class_id) REFERENCES edu_teaching_class(tenant_id,id),
 CONSTRAINT fk_edu_join_invite FOREIGN KEY(tenant_id,invitation_id) REFERENCES edu_course_invitation(tenant_id,id),
 CHECK(status IN (0,1,2))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

START TRANSACTION;
SET @edu_runs=(SELECT MIN(id) FROM system_menu WHERE component='edu/runs/index' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT item.name,item.permission,3,item.sort,@edu_runs
FROM (
 SELECT '查看教学班邀请码','edu:invite:list',10
 UNION ALL SELECT '创建或停用邀请码','edu:invite:edit',11
 UNION ALL SELECT '审批加入申请','edu:invite:approve',12
) item(name,permission,sort)
WHERE @edu_runs IS NOT NULL
AND NOT EXISTS(SELECT 1 FROM system_menu WHERE permission=item.permission AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id,path,icon,component,component_name,keep_alive)
SELECT '学习工作台','edu:workspace:learning',2,91,0,'/learning','ep:school','edu/learning/index','EduLearning',b'0'
WHERE NOT EXISTS (SELECT 1 FROM system_menu WHERE parent_id=0 AND path='/learning' AND deleted=b'0');
SET @edu_learning=(SELECT MIN(id) FROM system_menu WHERE parent_id=0 AND path='/learning' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT '使用邀请码加入教学班','edu:invite:join',3,0,@edu_learning
WHERE @edu_learning IS NOT NULL AND NOT EXISTS (SELECT 1 FROM system_menu WHERE permission='edu:invite:join' AND deleted=b'0');
COMMIT;
