package com.snapbuy.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.snapbuy.entity.AdminOperation;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface AdminOperationRepository extends EntityRepository<AdminOperation> {
    default List<AdminOperation> findTop100ByOrderByCreatedAtDesc() {
        return selectList(Wrappers.<AdminOperation>lambdaQuery().orderByDesc(AdminOperation::getCreatedAt, AdminOperation::getId).last("LIMIT 100"));
    }
}
