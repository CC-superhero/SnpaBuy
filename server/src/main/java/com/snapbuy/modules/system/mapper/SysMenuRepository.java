package com.snapbuy.modules.system.mapper;

import com.snapbuy.core.persistence.EntityRepository;

import com.snapbuy.modules.system.entity.SysMenu;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SysMenuRepository extends EntityRepository<SysMenu> {
}
