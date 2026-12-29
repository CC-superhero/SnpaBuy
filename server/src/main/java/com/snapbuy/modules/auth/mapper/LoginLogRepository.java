package com.snapbuy.modules.auth.mapper;

import com.snapbuy.core.persistence.EntityRepository;

import com.snapbuy.modules.auth.entity.LoginLog;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface LoginLogRepository extends EntityRepository<LoginLog> {
}
