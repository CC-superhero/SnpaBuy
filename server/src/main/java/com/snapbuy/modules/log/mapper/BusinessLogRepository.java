package com.snapbuy.modules.log.mapper;

import com.snapbuy.core.persistence.EntityRepository;

import com.snapbuy.modules.log.entity.BusinessLog;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface BusinessLogRepository extends EntityRepository<BusinessLog> {
}
