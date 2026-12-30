-- 仅已有库执行一次：新增“日志”目录，把四个日志页面归入该目录。页面和权限编码保持不变。
-- 目录本身只用于分组展示；自定义角色已授权的日志页面会沿上级目录继续生效。
insert into sys_menu (id, parent_id, side, kind, code, name, route_key, sort, visible, enabled, version, is_delete)
select '2137678670600000001', null, 2, 1, 'log:menu', '日志', null, 17, true, true, 0, 0
where not exists (select 1 from sys_menu where code = 'log:menu' and is_delete = 0);

update sys_menu set parent_id = '2137678670600000001', sort = 18
where code = 'login-log:read' and is_delete = 0;
update sys_menu set parent_id = '2137678670600000001', sort = 19
where code = 'log-api:read' and is_delete = 0;
update sys_menu set parent_id = '2137678670600000001', sort = 20
where code = 'log-business:read' and is_delete = 0;
update sys_menu set parent_id = '2137678670600000001', sort = 21
where code = 'log-error:read' and is_delete = 0;

insert into sys_role_menu (id, role_id, menu_id, is_delete)
select '2137678670600000002', r.id, '2137678670600000001', 0 from sys_role r
where r.code = 'ADMIN' and r.is_delete = 0
  and not exists (select 1 from sys_role_menu rm
                  where rm.role_id = r.id and rm.menu_id = '2137678670600000001' and rm.is_delete = 0);
