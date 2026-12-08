-- 教师、学生分别关联若依账号。迁移仅新增表、索引和菜单。
SET @edu_profile_class_key = IF(EXISTS (
    SELECT 1 FROM information_schema.statistics WHERE table_schema=DATABASE()
        AND table_name='edu_admin_class' AND index_name='uk_edu_class_tenant_college_id'
), 'SELECT 1', 'ALTER TABLE edu_admin_class ADD UNIQUE KEY uk_edu_class_tenant_college_id (tenant_id,college_id,id)');
PREPARE edu_profile_class_stmt FROM @edu_profile_class_key;
EXECUTE edu_profile_class_stmt;
DEALLOCATE PREPARE edu_profile_class_stmt;

CREATE TABLE IF NOT EXISTS edu_teacher_profile (
  id bigint NOT NULL AUTO_INCREMENT,
  user_id bigint NOT NULL,
  code varchar(32) NOT NULL COMMENT '教师工号',
  college_id bigint NOT NULL,
  office_id bigint NULL,
  title varchar(80) NULL,
  status tinyint NOT NULL COMMENT '0 有效，1 停用',
  creator varchar(64) DEFAULT '',
  create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updater varchar(64) DEFAULT '',
  update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted bit(1) NOT NULL DEFAULT b'0',
  tenant_id bigint NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_edu_teacher_user (tenant_id,user_id),
  UNIQUE KEY uk_edu_teacher_code (tenant_id,code),
  KEY idx_edu_teacher_scope (tenant_id,college_id,deleted,status),
  KEY idx_edu_teacher_office (tenant_id,office_id,deleted,status),
  CONSTRAINT fk_edu_teacher_college FOREIGN KEY (tenant_id,college_id) REFERENCES edu_org_unit (tenant_id,id),
  CONSTRAINT fk_edu_teacher_office FOREIGN KEY (tenant_id,office_id) REFERENCES edu_org_unit (tenant_id,id),
  CHECK (status IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS edu_student_profile (
  id bigint NOT NULL AUTO_INCREMENT,
  user_id bigint NOT NULL,
  code varchar(32) NOT NULL COMMENT '学生学号',
  college_id bigint NOT NULL,
  admin_class_id bigint NOT NULL,
  status tinyint NOT NULL COMMENT '0 在读，2 毕业归档',
  creator varchar(64) DEFAULT '',
  create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updater varchar(64) DEFAULT '',
  update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted bit(1) NOT NULL DEFAULT b'0',
  tenant_id bigint NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_edu_student_user (tenant_id,user_id),
  UNIQUE KEY uk_edu_student_code (tenant_id,code),
  KEY idx_edu_student_scope (tenant_id,college_id,deleted,status),
  KEY idx_edu_student_class (tenant_id,admin_class_id,deleted,status),
  CONSTRAINT fk_edu_student_class FOREIGN KEY (tenant_id,college_id,admin_class_id)
      REFERENCES edu_admin_class (tenant_id,college_id,id),
  CHECK (status IN (0,2))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS edu_profile_history (
  id bigint NOT NULL AUTO_INCREMENT,
  kind varchar(12) NOT NULL,
  profile_id bigint NOT NULL,
  event varchar(16) NOT NULL,
  from_college_id bigint NULL,
  to_college_id bigint NOT NULL,
  from_org_id bigint NULL COMMENT '教研室或行政班',
  to_org_id bigint NULL,
  from_status tinyint NULL,
  to_status tinyint NOT NULL,
  org_before varchar(170) NULL,
  org_after varchar(170) NOT NULL,
  effective_at datetime(6) NOT NULL,
  reason varchar(300) NULL,
  creator varchar(64) DEFAULT '',
  create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updater varchar(64) DEFAULT '',
  update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted bit(1) NOT NULL DEFAULT b'0',
  tenant_id bigint NOT NULL,
  PRIMARY KEY (id),
  KEY idx_edu_profile_history (tenant_id,kind,profile_id,deleted,id),
  CHECK (kind IN ('TEACHER','STUDENT')),
  CHECK (event IN ('CREATE','TRANSFER','ENABLE','DISABLE','ARCHIVE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

START TRANSACTION;
SET @edu_profile_root = (SELECT id FROM system_menu WHERE path='/education' AND name='教学管理'
    AND parent_id=0 AND type=1 AND deleted=b'0' LIMIT 1);
INSERT INTO system_menu (name,permission,type,sort,parent_id,path,icon,component,component_name,keep_alive)
SELECT '师生档案','edu:profile:list',2,4,@edu_profile_root,'profiles','ep:postcard','edu/profiles/index','EduProfiles',b'0'
WHERE @edu_profile_root IS NOT NULL AND NOT EXISTS
    (SELECT 1 FROM system_menu WHERE parent_id=@edu_profile_root AND path='profiles' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT action.name,action.permission,3,action.sort,parent.id
FROM system_menu parent CROSS JOIN (
    SELECT '查看档案及历史' AS name,'edu:profile:query' AS permission,1 AS sort
    UNION ALL SELECT '新增档案','edu:profile:add',2
    UNION ALL SELECT '修改档案','edu:profile:edit',3
    UNION ALL SELECT '调动或转班','edu:profile:transfer',4
    UNION ALL SELECT '档案状态维护','edu:profile:state',5
) action
WHERE parent.parent_id=@edu_profile_root AND parent.permission='edu:profile:list' AND parent.type=2 AND parent.deleted=b'0'
AND NOT EXISTS (SELECT 1 FROM system_menu WHERE permission=action.permission AND deleted=b'0');
COMMIT;
