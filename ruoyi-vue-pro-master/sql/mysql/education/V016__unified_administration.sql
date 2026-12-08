START TRANSACTION;
SET @apply = NOT EXISTS(SELECT 1 FROM infra_config WHERE config_key='edu.platform.navigation.v2' AND deleted=0);
SET @people=(SELECT MIN(id) FROM system_menu WHERE path='/system' AND parent_id=0 AND deleted=0);
SET @basis=(SELECT MIN(id) FROM system_menu WHERE path='/education' AND parent_id=0 AND deleted=0);
SET @teaching=(SELECT MIN(id) FROM system_menu WHERE path='/courses' AND parent_id=0 AND deleted=0);
SET @settings=(SELECT MIN(id) FROM system_menu WHERE path='/platform-settings' AND parent_id=0 AND deleted=0);
UPDATE system_menu SET name='组织与人员',sort=10 WHERE @apply AND id=@people;
UPDATE system_menu SET name='教学基础',sort=20 WHERE @apply AND id=@basis;
UPDATE system_menu SET name='教学管理',sort=30 WHERE @apply AND id=@teaching;
UPDATE system_menu SET name='学期管理' WHERE @apply AND permission='edu:calendar:list' AND type=2 AND deleted=0;
UPDATE system_menu SET name='专业、年级与行政班' WHERE @apply AND component='edu/org/index' AND deleted=0;
UPDATE system_menu SET name='学生管理' WHERE @apply AND component='edu/profiles/index' AND deleted=0;
UPDATE system_menu SET name='组织架构',component='edu/organization/index',keep_alive=b'0'
WHERE @apply AND component='system/dept/index' AND deleted=0;

INSERT INTO system_menu(name,type,sort,parent_id,path,icon,always_show)
SELECT '教学统计',1,50,0,'/teaching-statistics','ep:data-analysis',b'1'
WHERE NOT EXISTS(SELECT 1 FROM system_menu WHERE path='/teaching-statistics' AND parent_id=0 AND deleted=0);
SET @stats=(SELECT MIN(id) FROM system_menu WHERE path='/teaching-statistics' AND parent_id=0 AND deleted=0);
CREATE TEMPORARY TABLE edu_nav_v2_moves(menu_id bigint PRIMARY KEY,parent_id bigint);
INSERT INTO edu_nav_v2_moves SELECT id,@stats FROM system_menu
WHERE @apply AND permission='edu:operations:query' AND type=2 AND deleted=0;
INSERT INTO edu_nav_v2_moves SELECT id,@settings FROM system_menu
WHERE @apply AND path='/infra' AND parent_id=0 AND deleted=0;
INSERT INTO edu_nav_v2_moves SELECT id,@people FROM system_menu
WHERE @apply AND permission='edu:scope:list' AND type=2 AND deleted=0;
UPDATE system_menu m JOIN edu_nav_v2_moves x ON m.id=x.menu_id
SET m.path=CASE WHEN m.path LIKE '/%' THEN m.path ELSE CONCAT('/',m.path) END,m.parent_id=x.parent_id;
INSERT INTO system_role_menu(tenant_id,role_id,menu_id,creator,updater)
SELECT DISTINCT r.tenant_id,r.role_id,x.parent_id,'education','education'
FROM edu_nav_v2_moves x JOIN system_role_menu r ON r.menu_id=x.menu_id AND r.deleted=0
WHERE NOT EXISTS(SELECT 1 FROM system_role_menu p WHERE p.tenant_id=r.tenant_id AND p.role_id=r.role_id AND p.menu_id=x.parent_id AND p.deleted=0);
UPDATE system_tenant_package p SET menu_ids=JSON_ARRAY_APPEND(menu_ids,'$',CAST(@stats AS UNSIGNED))
WHERE @apply AND deleted=0 AND JSON_VALID(menu_ids)
AND NOT JSON_CONTAINS(menu_ids,CAST(@stats AS JSON))
AND EXISTS(SELECT 1 FROM edu_nav_v2_moves x WHERE x.parent_id=@stats AND JSON_CONTAINS(p.menu_ids,CAST(x.menu_id AS JSON)));
UPDATE system_tenant_package p SET menu_ids=JSON_ARRAY_APPEND(menu_ids,'$',CAST(@settings AS UNSIGNED))
WHERE @apply AND deleted=0 AND JSON_VALID(menu_ids)
AND NOT JSON_CONTAINS(menu_ids,CAST(@settings AS JSON))
AND EXISTS(SELECT 1 FROM edu_nav_v2_moves x WHERE x.parent_id=@settings AND JSON_CONTAINS(p.menu_ids,CAST(x.menu_id AS JSON)));
UPDATE system_tenant_package p SET menu_ids=JSON_ARRAY_APPEND(menu_ids,'$',CAST(@people AS UNSIGNED))
WHERE @apply AND deleted=0 AND JSON_VALID(menu_ids)
AND NOT JSON_CONTAINS(menu_ids,CAST(@people AS JSON))
AND EXISTS(SELECT 1 FROM edu_nav_v2_moves x WHERE x.parent_id=@people AND JSON_CONTAINS(p.menu_ids,CAST(x.menu_id AS JSON)));
DROP TEMPORARY TABLE edu_nav_v2_moves;
UPDATE edu_org_unit u JOIN system_dept d ON d.id=u.dept_id AND d.tenant_id=u.tenant_id AND d.deleted=0
SET u.name=d.name WHERE @apply AND u.deleted=0;
INSERT INTO infra_config(category,type,name,config_key,value,visible,remark)
SELECT 'edu-brand',2,'管理整合迁移','edu.platform.navigation.v2','true',b'0','统一组织与人员、学期和教学基础入口'
WHERE @apply;
COMMIT;
