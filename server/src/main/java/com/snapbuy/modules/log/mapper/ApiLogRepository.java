package com.snapbuy.modules.log.mapper;

import com.snapbuy.core.persistence.EntityRepository;

import com.snapbuy.modules.log.entity.ApiLog;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ApiLogRepository extends EntityRepository<ApiLog> {
}
