-- The local school uses the native platform tenant (1). Other tenants retain their own role administration.
START TRANSACTION;
CREATE TEMPORARY TABLE edu_role_template_seed (
    code varchar(100) PRIMARY KEY, name varchar(30) NOT NULL,
    sort int NOT NULL, data_scope tinyint NOT NULL
) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
INSERT INTO edu_role_template_seed VALUES
    ('edu_school_operations','行政管理人员',201,2),
    ('edu_school_dean','院长',202,4),
    ('edu_school_office_head','教研室主任',203,3),
    ('edu_school_instructor','专任教师',204,5),
    ('edu_school_learner','学生',205,5);

-- Any previous role row, including a deleted one, suppresses reseeding.
DELETE seed FROM edu_role_template_seed seed
WHERE EXISTS (SELECT 1 FROM system_role r WHERE r.tenant_id=1 AND r.code=seed.code)
   OR NOT EXISTS (SELECT 1 FROM system_tenant t WHERE t.id=1 AND t.deleted=b'0');

INSERT INTO system_role (tenant_id,name,code,sort,status,type,data_scope,data_scope_dept_ids,remark)
SELECT 1,name,code,sort,0,2,data_scope,'[]','教学角色模板。按需授予教学数据范围及分配用户。'
FROM edu_role_template_seed;

INSERT INTO system_role_menu (tenant_id,role_id,menu_id)
SELECT 1,r.id,m.id
FROM edu_role_template_seed seed
JOIN system_role r ON r.tenant_id=1 AND r.code=seed.code
JOIN system_menu m ON m.deleted=b'0' AND (
    (seed.code IN ('edu_school_operations','edu_school_dean','edu_school_office_head')
      AND m.permission='edu:operations:query')
    OR (seed.code='edu_school_instructor' AND (
      (m.parent_id=0 AND m.path='/courses') OR m.permission IN (
      'edu:workspace:teaching','edu:course:list','edu:course:query','edu:course:add','edu:course:edit',
      'edu:course:copy','edu:course:favorite','edu:course:team','edu:offering:list','edu:offering:edit',
      'edu:offering:state','edu:class:list','edu:class:edit','edu:class:members','edu:class:roster',
      'edu:class:transfer','edu:invite:list','edu:invite:edit','edu:invite:approve','edu:resource:personal',
      'edu:course:resources','edu:course:resources-edit','edu:chapter:query','edu:chapter:edit',
      'edu:chapter:publish','edu:chapter:progress','edu:announcement:query','edu:announcement:edit',
      'edu:announcement:publish','edu:announcement:stats')))
    OR (seed.code='edu_school_learner' AND m.permission IN (
      'edu:workspace:learning','edu:invite:join','edu:chapter:learn','edu:announcement:read'))
);
DROP TEMPORARY TABLE edu_role_template_seed;
COMMIT;
