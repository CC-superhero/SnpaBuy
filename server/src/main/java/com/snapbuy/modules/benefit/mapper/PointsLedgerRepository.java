package com.snapbuy.modules.benefit.mapper;

import com.snapbuy.core.persistence.EntityRepository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.snapbuy.modules.benefit.entity.PointsLedger;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PointsLedgerRepository extends EntityRepository<PointsLedger> {
    default List<PointsLedger> findByOwnerIdOrderByCreatedAtDesc(String ownerId) {
        return selectList(Wrappers.<PointsLedger>lambdaQuery().eq(PointsLedger::getOwnerId, ownerId)
                .orderByDesc(PointsLedger::getCreatedAt, PointsLedger::getId));
    }
}
