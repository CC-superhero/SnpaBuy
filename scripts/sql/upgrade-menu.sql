-- 仅旧版 sys_menu 执行一次，保留原有菜单、编号和角色关联。
alter table sys_menu add column menu_alias varchar(80);
alter table sys_menu add column remark varchar(255);
