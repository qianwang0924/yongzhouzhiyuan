-- 管理工作台产品化。原菜单与权限主键保留，新增的父目录继承原子菜单的导航关系。
START TRANSACTION;
SET @edu_nav_pending = NOT EXISTS (
    SELECT 1 FROM infra_config WHERE config_key='edu.platform.navigation.v1' AND deleted=b'0'
);
INSERT INTO system_menu (name,type,sort,parent_id,path,icon,always_show)
SELECT '平台设置',1,70,0,'/platform-settings','ep:setting',b'1'
WHERE @edu_nav_pending AND NOT EXISTS (
    SELECT 1 FROM system_menu WHERE path='/platform-settings' AND parent_id=0 AND deleted=b'0'
);
SET @edu_settings = (SELECT MIN(id) FROM system_menu WHERE path='/platform-settings' AND parent_id=0 AND deleted=b'0');

UPDATE system_menu SET name='用户与权限',sort=60,icon='ep:user'
WHERE @edu_nav_pending AND parent_id=0 AND path='/system' AND deleted=b'0';
UPDATE system_menu SET name='系统运维',sort=80,icon='ep:monitor'
WHERE @edu_nav_pending AND parent_id=0 AND path='/infra' AND deleted=b'0';
UPDATE system_menu SET sort=10,icon='ep:school'
WHERE @edu_nav_pending AND parent_id=0 AND path='/education' AND deleted=b'0';
UPDATE system_menu SET name='学年学期',icon='ep:calendar'
WHERE @edu_nav_pending AND permission='edu:calendar:list' AND type=2 AND deleted=b'0';
UPDATE system_menu SET name='师生导入导出',icon='ep:upload'
WHERE @edu_nav_pending AND permission='edu:batch:list' AND type=2 AND deleted=b'0';

DROP TEMPORARY TABLE IF EXISTS edu_nav_moves;
CREATE TEMPORARY TABLE edu_nav_moves (menu_id BIGINT PRIMARY KEY, parent_id BIGINT NOT NULL, path VARCHAR(200) NOT NULL);
INSERT INTO edu_nav_moves (menu_id,parent_id,path)
SELECT id,CASE WHEN id=12 THEN 2 ELSE @edu_settings END,
    CASE id WHEN 9 THEN '/system/dict' WHEN 10 THEN '/infra/config'
        WHEN 181 THEN '/system/tenant' WHEN 193 THEN '/infra/file'
        WHEN 772 THEN '/system/messages' WHEN 12 THEN '/system/log' END
FROM system_menu
WHERE @edu_nav_pending AND @edu_settings IS NOT NULL AND deleted=b'0' AND (
 (id=9 AND parent_id=1 AND path='dict') OR (id=10 AND parent_id=2 AND path='config')
 OR (id=181 AND parent_id=1 AND path='tenant') OR (id=193 AND parent_id=2 AND path='file')
 OR (id=772 AND parent_id=1 AND path='messages') OR (id=12 AND parent_id=1 AND path='log')
);
UPDATE system_menu m JOIN edu_nav_moves x ON x.menu_id=m.id SET m.parent_id=x.parent_id,m.path=x.path;
UPDATE system_menu SET name='系统参数',sort=20,icon='ep:tools' WHERE @edu_nav_pending AND id=10 AND path='/infra/config';
UPDATE system_menu SET name='文件存储' WHERE @edu_nav_pending AND id=187 AND parent_id=193;
UPDATE system_menu SET visible=b'0'
WHERE @edu_nav_pending AND deleted=b'0' AND (
    (parent_id=0 AND path IN ('/pay','/bpm','/report','/mp','/member','/mall','/crm','/erp','/ai1','/iot','/mes','/wms',
        '/im','/hrm','/cms','/fms','/pms','/oa','/eam','/ai2','/workbench','/chart-center',
        'https://www.iocoder.cn','https://doc.iocoder.cn/','https://cloud.iocoder.cn'))
    OR id IN (18,19,20,83,85,98,195,201,271,318,529,565,25447)
);

INSERT INTO system_role_menu (role_id,menu_id,tenant_id,creator,updater)
SELECT DISTINCT current_grant.role_id,moved.parent_id,current_grant.tenant_id,'education','education'
FROM edu_nav_moves moved
JOIN system_role_menu current_grant ON current_grant.menu_id=moved.menu_id AND current_grant.deleted=b'0'
LEFT JOIN system_role_menu parent_grant ON parent_grant.role_id=current_grant.role_id
    AND parent_grant.tenant_id=current_grant.tenant_id AND parent_grant.menu_id=moved.parent_id AND parent_grant.deleted=b'0'
WHERE parent_grant.id IS NULL;

UPDATE system_tenant_package p SET p.menu_ids=JSON_ARRAY_APPEND(p.menu_ids,'$',CAST(@edu_settings AS UNSIGNED))
WHERE @edu_nav_pending AND @edu_settings IS NOT NULL AND p.deleted=b'0' AND JSON_VALID(p.menu_ids)
  AND NOT JSON_CONTAINS(p.menu_ids,CAST(@edu_settings AS JSON))
  AND EXISTS (SELECT 1 FROM edu_nav_moves x WHERE x.parent_id=@edu_settings AND JSON_CONTAINS(p.menu_ids,CAST(x.menu_id AS JSON)));
UPDATE system_tenant_package p SET p.menu_ids=JSON_ARRAY_APPEND(p.menu_ids,'$',2)
WHERE @edu_nav_pending AND p.deleted=b'0' AND JSON_VALID(p.menu_ids)
  AND NOT JSON_CONTAINS(p.menu_ids,CAST(2 AS JSON))
  AND EXISTS (SELECT 1 FROM edu_nav_moves x WHERE x.parent_id=2 AND JSON_CONTAINS(p.menu_ids,CAST(x.menu_id AS JSON)));
DROP TEMPORARY TABLE edu_nav_moves;

INSERT INTO system_menu (name,permission,type,sort,parent_id,path,icon,component,component_name,keep_alive)
SELECT '平台品牌','infra:config:query',2,0,@edu_settings,'brand','ep:brush','edu/brand/index','EduBrand',b'0'
WHERE @edu_settings IS NOT NULL AND NOT EXISTS (
    SELECT 1 FROM system_menu WHERE component='edu/brand/index' AND deleted=b'0'
);

INSERT INTO infra_config (category,type,name,config_key,value,visible,remark)
SELECT 'edu-brand',2,item.label,item.config_key,item.config_value,item.visible,item.remark
FROM (
    SELECT '平台名称' label,'edu.brand.name' config_key,'智慧教学管理平台' config_value,b'1' visible,'登录、页面标题及工作台的平台名称' remark
    UNION ALL SELECT '学校名称','edu.brand.school','',b'1','可选。请填写经确认的学校名称'
    UNION ALL SELECT '平台标识','edu.brand.logo','',b'1','可选。使用站内绝对路径或 HTTPS 图片地址'
    UNION ALL SELECT '主题色','edu.brand.color','#2457B7',b'1','六位十六进制色值'
    UNION ALL SELECT '显示租户入口','edu.brand.show-tenants','false',b'1','仅控制管理界面中的租户入口'
    UNION ALL SELECT '导航迁移完成','edu.platform.navigation.v1','true',b'0','部署迁移标记'
) item
WHERE NOT EXISTS (SELECT 1 FROM infra_config c WHERE c.config_key=item.config_key AND c.deleted=b'0');
COMMIT;
