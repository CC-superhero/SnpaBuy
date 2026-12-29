package com.snapbuy.modules.system.mapper;

import com.snapbuy.core.persistence.EntityRepository;

import com.snapbuy.modules.system.entity.RoleMenu;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface RoleMenuRepository extends EntityRepository<RoleMenu> {
    @org.apache.ibatis.annotations.Update("""
        update sys_role_menu set is_delete = 0, updated_by = #{actor}, updated_at = current_timestamp(6)
        where role_id = #{owner} and menu_id = #{item} and is_delete = 1
        """)
    int restore(String owner, String item, String actor);
}
