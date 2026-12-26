package com.snapbuy.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.snapbuy.entity.PointsLedger;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PointsLedgerRepository extends EntityRepository<PointsLedger> {
    default List<PointsLedger> findByOwnerIdOrderByCreatedAtDesc(Long ownerId) {
        return selectList(Wrappers.<PointsLedger>lambdaQuery().eq(PointsLedger::getOwnerId, ownerId)
                .orderByDesc(PointsLedger::getCreatedAt, PointsLedger::getId));
    }
}
