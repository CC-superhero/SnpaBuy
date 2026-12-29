package com.snapbuy.modules.operation.mapper;

import com.snapbuy.core.persistence.EntityRepository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.snapbuy.modules.operation.entity.AdminOperation;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AdminOperationRepository extends EntityRepository<AdminOperation> {
    default List<AdminOperation> findTop100ByOrderByCreatedAtDesc() {
        return selectList(Wrappers.<AdminOperation>lambdaQuery().orderByDesc(AdminOperation::getCreatedAt, AdminOperation::getId).last("LIMIT 100"));
    }
}
