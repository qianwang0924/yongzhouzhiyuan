-- Excel 预检与确认批次。无账号密码或二进制文件。
CREATE TABLE IF NOT EXISTS edu_import_batch (
  id bigint NOT NULL AUTO_INCREMENT,
  owner_user_id bigint NOT NULL,
  kind varchar(12) NOT NULL,
  college_id bigint NOT NULL,
  unit_id bigint NULL,
  create_accounts bit(1) NOT NULL DEFAULT b'0',
  status varchar(12) NOT NULL,
  source_digest char(64) NOT NULL,
  rows_json json NULL,
  row_count int NOT NULL,
  created_accounts int NOT NULL DEFAULT 0,
  expires_at datetime NOT NULL,
  applied_at datetime NULL,
  creator varchar(64) DEFAULT '',
  create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updater varchar(64) DEFAULT '',
  update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  deleted bit(1) NOT NULL DEFAULT b'0',
  tenant_id bigint NOT NULL,
  PRIMARY KEY (id),
  KEY idx_edu_batch_owner (tenant_id,owner_user_id,deleted,id),
  KEY idx_edu_batch_expiry (expires_at,status),
  CONSTRAINT fk_edu_batch_college FOREIGN KEY (tenant_id,college_id) REFERENCES edu_org_unit (tenant_id,id),
  CHECK (kind IN ('TEACHER','STUDENT')),
  CHECK (status IN ('READY','INVALID','APPLIED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

START TRANSACTION;
SET @edu_batch_root = (SELECT id FROM system_menu WHERE path='/education' AND name='教学管理'
    AND parent_id=0 AND type=1 AND deleted=b'0' LIMIT 1);
INSERT INTO system_menu (name,permission,type,sort,parent_id,path,icon,component,component_name,keep_alive)
SELECT 'Excel 导入导出','edu:batch:list',2,5,@edu_batch_root,'batches','ep:document','edu/batches/index','EduBatches',b'0'
WHERE @edu_batch_root IS NOT NULL AND NOT EXISTS
    (SELECT 1 FROM system_menu WHERE parent_id=@edu_batch_root AND path='batches' AND deleted=b'0');
INSERT INTO system_menu (name,permission,type,sort,parent_id)
SELECT item.name,item.permission,3,item.sort,parent.id
FROM system_menu parent CROSS JOIN (
    SELECT '下载模板及预检' AS name,'edu:batch:validate' AS permission,1 AS sort
    UNION ALL SELECT '确认导入','edu:batch:commit',2
    UNION ALL SELECT '导出授权数据','edu:batch:export',3
    UNION ALL SELECT '导入时新建账号','edu:batch:account',4
) item
WHERE parent.parent_id=@edu_batch_root AND parent.permission='edu:batch:list' AND parent.type=2 AND parent.deleted=b'0'
AND NOT EXISTS (SELECT 1 FROM system_menu WHERE permission=item.permission AND deleted=b'0');
COMMIT;
