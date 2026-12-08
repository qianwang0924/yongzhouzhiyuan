-- 教学日历与按角色、操作绑定的教学数据范围。
-- 在同一数据库串行执行，可重复运行；菜单与字典只补充缺失记录。
CREATE TABLE IF NOT EXISTS edu_academic_year (
  id bigint NOT NULL AUTO_INCREMENT,
  code varchar(32) NOT NULL,
  name varchar(80) NOT NULL,
  starts_at date NOT NULL,
  ends_at date NOT NULL,
  status tinyint NOT NULL,
  creator varchar(64) DEFAULT '',
  create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updater varchar(64) DEFAULT '',
  update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted bit(1) NOT NULL DEFAULT b'0',
  tenant_id bigint NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_edu_year_tenant_id (tenant_id,id),
  UNIQUE KEY uk_edu_year_code (tenant_id,code),
  UNIQUE KEY uk_edu_year_name (tenant_id,name),
  KEY idx_edu_year_page (tenant_id,deleted,status,starts_at),
  CHECK (starts_at < ends_at),
  CHECK (status IN (0,2))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS edu_semester (
  id bigint NOT NULL AUTO_INCREMENT,
  code varchar(32) NOT NULL,
  name varchar(80) NOT NULL,
  starts_at date NOT NULL,
  ends_at date NOT NULL,
  status tinyint NOT NULL,
  academic_year_id bigint NOT NULL,
  current_flag tinyint(1) NOT NULL DEFAULT 0,
  creator varchar(64) DEFAULT '',
  create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updater varchar(64) DEFAULT '',
  update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted bit(1) NOT NULL DEFAULT b'0',
  tenant_id bigint NOT NULL,
  current_slot tinyint GENERATED ALWAYS AS (CASE WHEN current_flag = 1 AND deleted = b'0' THEN 1 END) STORED,
  PRIMARY KEY (id),
  UNIQUE KEY uk_edu_semester_code (tenant_id,academic_year_id,code),
  UNIQUE KEY uk_edu_semester_name (tenant_id,academic_year_id,name),
  UNIQUE KEY uk_edu_semester_current (tenant_id,current_slot),
  KEY idx_edu_semester_page (tenant_id,deleted,academic_year_id,status,starts_at),
  CONSTRAINT fk_edu_semester_year FOREIGN KEY (tenant_id,academic_year_id) REFERENCES edu_academic_year (tenant_id,id),
  CHECK (starts_at < ends_at),
  CHECK (status IN (0,1,2)),
  CHECK (current_flag IN (0,1) AND (current_flag = 0 OR status = 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS edu_scope_assignment (
  id bigint NOT NULL AUTO_INCREMENT,
  role_id bigint NOT NULL,
  permission varchar(100) NOT NULL,
  academic_year_id bigint NOT NULL COMMENT '0 表示当前租户，否则为学年 ID',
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
  UNIQUE KEY uk_edu_scope_active (tenant_id,role_id,permission,academic_year_id,active_slot),
  KEY idx_edu_scope_action (tenant_id,permission,role_id,deleted,revoked_at,expires_at),
  CHECK (academic_year_id >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

START TRANSACTION;
INSERT INTO system_menu (name,type,sort,parent_id,path,icon,always_show)
SELECT '教学管理',1,45,0,'/education','ep:reading',b'1'
WHERE NOT EXISTS (SELECT 1 FROM system_menu WHERE path='/education' AND parent_id=0 AND deleted=b'0');
SET @edu_menu_root = (SELECT id FROM system_menu WHERE path='/education' AND name='教学管理'
    AND parent_id=0 AND type=1 AND deleted=b'0' LIMIT 1);
INSERT INTO system_menu (name,permission,type,sort,parent_id,path,icon,component,component_name,keep_alive)
SELECT '教学日历','edu:calendar:list',2,1,@edu_menu_root,'calendar','ep:calendar','edu/calendar/index','EduCalendar',b'0'
WHERE @edu_menu_root IS NOT NULL AND NOT EXISTS
    (SELECT 1 FROM system_menu WHERE parent_id=@edu_menu_root AND path='calendar' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id,path,icon,component,component_name,keep_alive)
SELECT '教学数据授权','edu:scope:list',2,2,@edu_menu_root,'scopes','ep:lock','edu/scopes/index','EduScopes',b'0'
WHERE @edu_menu_root IS NOT NULL AND NOT EXISTS
    (SELECT 1 FROM system_menu WHERE parent_id=@edu_menu_root AND path='scopes' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT '教学日历详情','edu:calendar:query',3,1,parent.id
FROM system_menu parent
WHERE parent.parent_id=@edu_menu_root AND parent.permission='edu:calendar:list' AND parent.type=2 AND parent.deleted=b'0'
AND NOT EXISTS (SELECT 1 FROM system_menu WHERE permission='edu:calendar:query' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT '新增学年学期','edu:calendar:add',3,2,parent.id
FROM system_menu parent
WHERE parent.parent_id=@edu_menu_root AND parent.permission='edu:calendar:list' AND parent.type=2 AND parent.deleted=b'0'
AND NOT EXISTS (SELECT 1 FROM system_menu WHERE permission='edu:calendar:add' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT '修改学年学期','edu:calendar:edit',3,3,parent.id
FROM system_menu parent
WHERE parent.parent_id=@edu_menu_root AND parent.permission='edu:calendar:list' AND parent.type=2 AND parent.deleted=b'0'
AND NOT EXISTS (SELECT 1 FROM system_menu WHERE permission='edu:calendar:edit' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT '启停及设置当前学期','edu:calendar:activate',3,4,parent.id
FROM system_menu parent
WHERE parent.parent_id=@edu_menu_root AND parent.permission='edu:calendar:list' AND parent.type=2 AND parent.deleted=b'0'
AND NOT EXISTS (SELECT 1 FROM system_menu WHERE permission='edu:calendar:activate' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT '归档学年学期','edu:calendar:archive',3,5,parent.id
FROM system_menu parent
WHERE parent.parent_id=@edu_menu_root AND parent.permission='edu:calendar:list' AND parent.type=2 AND parent.deleted=b'0'
AND NOT EXISTS (SELECT 1 FROM system_menu WHERE permission='edu:calendar:archive' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT '授予教学数据范围','edu:scope:grant',3,6,parent.id
FROM system_menu parent
WHERE parent.parent_id=@edu_menu_root AND parent.permission='edu:scope:list' AND parent.type=2 AND parent.deleted=b'0'
AND NOT EXISTS (SELECT 1 FROM system_menu WHERE permission='edu:scope:grant' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT '撤销教学数据范围','edu:scope:revoke',3,7,parent.id
FROM system_menu parent
WHERE parent.parent_id=@edu_menu_root AND parent.permission='edu:scope:list' AND parent.type=2 AND parent.deleted=b'0'
AND NOT EXISTS (SELECT 1 FROM system_menu WHERE permission='edu:scope:revoke' AND deleted=b'0');

INSERT INTO system_dict_type (name,type,status)
SELECT '教学日历状态','edu_calendar_status',0
WHERE NOT EXISTS (SELECT 1 FROM system_dict_type WHERE type='edu_calendar_status' AND deleted=b'0');
INSERT INTO system_dict_data (sort,label,value,dict_type,status,color_type)
SELECT 0,'启用','0','edu_calendar_status',0,'success'
WHERE NOT EXISTS (SELECT 1 FROM system_dict_data WHERE dict_type='edu_calendar_status' AND value='0' AND deleted=b'0');
INSERT INTO system_dict_data (sort,label,value,dict_type,status,color_type)
SELECT 1,'停用','1','edu_calendar_status',0,'info'
WHERE NOT EXISTS (SELECT 1 FROM system_dict_data WHERE dict_type='edu_calendar_status' AND value='1' AND deleted=b'0');
INSERT INTO system_dict_data (sort,label,value,dict_type,status,color_type)
SELECT 2,'已归档','2','edu_calendar_status',0,'warning'
WHERE NOT EXISTS (SELECT 1 FROM system_dict_data WHERE dict_type='edu_calendar_status' AND value='2' AND deleted=b'0');
COMMIT;
