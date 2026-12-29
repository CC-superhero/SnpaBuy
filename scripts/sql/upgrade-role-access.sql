-- 已有库停服备份后执行一次；新库直接用 schema.sql。保留所有原始角色、绑定和菜单。
alter table sys_role add column user_access boolean not null default false;
alter table sys_role add column admin_access boolean not null default false;

update sys_role set user_access = true, admin_access = (code = 'ADMIN')
where is_delete = 0 and builtin = true and code in ('USER', 'ADMIN');

-- 旧自定义角色只支持管理端。可见性不影响授权；排除仅有目录和父级停用的记录。
update sys_role set admin_access = true
where is_delete = 0 and builtin = false and id in (
    -- 页面移到新目录后，旧角色未必直接关联该目录；按运行时规则从授权节点向上验证。
    with recursive active_nodes (role_id, parent_id) as (
        select rm.role_id, m.parent_id
        from sys_role_menu rm join sys_menu m on m.id = rm.menu_id
        where rm.is_delete = 0 and m.is_delete = 0 and m.enabled = true and m.side = 2 and m.kind in (2, 3)
        union all
        select n.role_id, m.parent_id from active_nodes n
        join sys_menu m on m.id = n.parent_id and m.is_delete = 0 and m.enabled = true and m.side = 2
        left join sys_role_menu rm on rm.menu_id = m.id and rm.role_id = n.role_id and rm.is_delete = 0
        where m.kind = 1 or rm.id is not null
    )
    select role_id from active_nodes where parent_id is null
);
