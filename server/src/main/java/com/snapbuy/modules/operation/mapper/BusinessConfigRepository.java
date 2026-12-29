package com.snapbuy.modules.operation.mapper;

import com.snapbuy.core.persistence.EntityRepository;

import com.snapbuy.modules.operation.entity.BusinessConfig;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface BusinessConfigRepository extends EntityRepository<BusinessConfig> {

}
