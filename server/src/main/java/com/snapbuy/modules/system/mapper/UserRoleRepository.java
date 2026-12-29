package com.snapbuy.modules.system.mapper;

import com.snapbuy.core.persistence.EntityRepository;

import com.snapbuy.modules.system.entity.UserRole;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserRoleRepository extends EntityRepository<UserRole> {
    @org.apache.ibatis.annotations.Update("""
        update sys_user_role set is_delete = 0, updated_by = #{actor}, updated_at = current_timestamp(6)
        where user_id = #{owner} and role_id = #{item} and is_delete = 1
        """)
    int restore(String owner, String item, String actor);
}
