-- 教学组织独立记录、学院授权及动态菜单。与 V001 按版本串行执行。
CREATE TABLE IF NOT EXISTS edu_org_unit (
  id bigint NOT NULL AUTO_INCREMENT,
  name varchar(80) NOT NULL,
  status tinyint NOT NULL,
  dept_id bigint NOT NULL,
  parent_id bigint NULL,
  kind tinyint NOT NULL COMMENT '1 学院，2 教研室',
  code varchar(32) NOT NULL,
  creator varchar(64) DEFAULT '',
  create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updater varchar(64) DEFAULT '',
  update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted bit(1) NOT NULL DEFAULT b'0',
  tenant_id bigint NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_edu_unit_tenant_id (tenant_id,id),
  UNIQUE KEY uk_edu_unit_dept (tenant_id,dept_id),
  UNIQUE KEY uk_edu_unit_code (tenant_id,code),
  KEY idx_edu_unit_scope (tenant_id,kind,deleted,parent_id,status),
  CONSTRAINT fk_edu_unit_parent FOREIGN KEY (tenant_id,parent_id) REFERENCES edu_org_unit (tenant_id,id),
  CHECK ((kind = 1 AND parent_id IS NULL) OR (kind = 2 AND parent_id IS NOT NULL)),
  CHECK (status IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS edu_major (
  id bigint NOT NULL AUTO_INCREMENT,
  name varchar(80) NOT NULL,
  status tinyint NOT NULL,
  college_id bigint NOT NULL,
  code varchar(32) NOT NULL,
  creator varchar(64) DEFAULT '',
  create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updater varchar(64) DEFAULT '',
  update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted bit(1) NOT NULL DEFAULT b'0',
  tenant_id bigint NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_edu_major_owner (tenant_id,college_id,id),
  UNIQUE KEY uk_edu_major_code (tenant_id,college_id,code),
  KEY idx_edu_major_scope (tenant_id,deleted,college_id,status),
  CONSTRAINT fk_edu_major_college FOREIGN KEY (tenant_id,college_id) REFERENCES edu_org_unit (tenant_id,id),
  CHECK (status IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS edu_grade_level (
  id bigint NOT NULL AUTO_INCREMENT,
  name varchar(80) NOT NULL,
  status tinyint NOT NULL,
  entry_year smallint NOT NULL,
  creator varchar(64) DEFAULT '',
  create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updater varchar(64) DEFAULT '',
  update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted bit(1) NOT NULL DEFAULT b'0',
  tenant_id bigint NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_edu_grade_tenant_id (tenant_id,id),
  UNIQUE KEY uk_edu_grade_entry_year (tenant_id,entry_year),
  CHECK (entry_year BETWEEN 1900 AND 9999),
  CHECK (status IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS edu_admin_class (
  id bigint NOT NULL AUTO_INCREMENT,
  name varchar(80) NOT NULL,
  status tinyint NOT NULL,
  college_id bigint NOT NULL,
  major_id bigint NOT NULL,
  grade_level_id bigint NOT NULL,
  code varchar(32) NOT NULL,
  creator varchar(64) DEFAULT '',
  create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updater varchar(64) DEFAULT '',
  update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted bit(1) NOT NULL DEFAULT b'0',
  tenant_id bigint NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_edu_class_code (tenant_id,major_id,grade_level_id,code),
  KEY idx_edu_class_scope (tenant_id,deleted,college_id,status),
  KEY idx_edu_class_major (tenant_id,college_id,major_id,status),
  KEY idx_edu_class_grade (tenant_id,grade_level_id,status),
  CONSTRAINT fk_edu_class_major FOREIGN KEY (tenant_id,college_id,major_id) REFERENCES edu_major (tenant_id,college_id,id),
  CONSTRAINT fk_edu_class_grade FOREIGN KEY (tenant_id,grade_level_id) REFERENCES edu_grade_level (tenant_id,id),
  CHECK (status IN (0,1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS edu_org_scope_assignment (
  id bigint NOT NULL AUTO_INCREMENT,
  role_id bigint NOT NULL,
  permission varchar(100) NOT NULL,
  college_id bigint NOT NULL COMMENT '0 表示当前租户，否则为教学学院 ID',
  expires_at datetime DEFAULT NULL,
  revoked_at datetime DEFAULT NULL,
  creator varchar(64) DEFAULT '',
  create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updater varchar(64) DEFAULT '',
  update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted bit(1) NOT NULL DEFAULT b'0',
  tenant_id bigint NOT NULL,
  active_slot tinyint GENERATED ALWAYS AS (CASE WHEN revoked_at IS NULL AND deleted = b'0' THEN 1 END) STORED,
  PRIMARY KEY (id),
  UNIQUE KEY uk_edu_org_scope_active (tenant_id,role_id,permission,college_id,active_slot),
  KEY idx_edu_org_scope_action (tenant_id,permission,role_id,deleted,revoked_at,expires_at),
  CHECK (college_id >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

START TRANSACTION;
SET @edu_org_root = (SELECT id FROM system_menu WHERE path='/education' AND name='教学管理'
    AND parent_id=0 AND type=1 AND deleted=b'0' LIMIT 1);
INSERT INTO system_menu (name,permission,type,sort,parent_id,path,icon,component,component_name,keep_alive)
SELECT '教学组织','edu:org:list',2,3,@edu_org_root,'org','ep:office-building','edu/org/index','EduOrganization',b'0'
WHERE @edu_org_root IS NOT NULL AND NOT EXISTS
    (SELECT 1 FROM system_menu WHERE parent_id=@edu_org_root AND path='org' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT '查看教学组织','edu:org:query',3,1,parent.id
FROM system_menu parent
WHERE parent.parent_id=@edu_org_root AND parent.permission='edu:org:list' AND parent.type=2 AND parent.deleted=b'0'
AND NOT EXISTS (SELECT 1 FROM system_menu WHERE permission='edu:org:query' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT '新增教学组织','edu:org:add',3,2,parent.id
FROM system_menu parent
WHERE parent.parent_id=@edu_org_root AND parent.permission='edu:org:list' AND parent.type=2 AND parent.deleted=b'0'
AND NOT EXISTS (SELECT 1 FROM system_menu WHERE permission='edu:org:add' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT '修改教学组织','edu:org:edit',3,3,parent.id
FROM system_menu parent
WHERE parent.parent_id=@edu_org_root AND parent.permission='edu:org:list' AND parent.type=2 AND parent.deleted=b'0'
AND NOT EXISTS (SELECT 1 FROM system_menu WHERE permission='edu:org:edit' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT '启用或停用教学组织','edu:org:disable',3,4,parent.id
FROM system_menu parent
WHERE parent.parent_id=@edu_org_root AND parent.permission='edu:org:list' AND parent.type=2 AND parent.deleted=b'0'
AND NOT EXISTS (SELECT 1 FROM system_menu WHERE permission='edu:org:disable' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT '教学组织统计','edu:org:stats',3,5,parent.id
FROM system_menu parent
WHERE parent.parent_id=@edu_org_root AND parent.permission='edu:org:list' AND parent.type=2 AND parent.deleted=b'0'
AND NOT EXISTS (SELECT 1 FROM system_menu WHERE permission='edu:org:stats' AND deleted=b'0');
COMMIT;
