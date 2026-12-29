package com.snapbuy.modules.system.mapper;

import com.snapbuy.core.persistence.EntityRepository;

import com.snapbuy.modules.system.entity.SysRole;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SysRoleRepository extends EntityRepository<SysRole> {
    java.util.List<SysRole> activeRoles(String userId);
    boolean soleTerminalForAnyUser(String roleId);
    java.util.List<com.snapbuy.modules.system.entity.SysMenu> grants(String userId);
}
