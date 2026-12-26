package com.snapbuy.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.snapbuy.entity.Coupon;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CouponRepository extends EntityRepository<Coupon> {
    default List<Coupon> findByOwnerIdOrderByCreatedAtDesc(Long ownerId) {
        return selectList(Wrappers.<Coupon>lambdaQuery().eq(Coupon::getOwnerId, ownerId)
                .orderByDesc(Coupon::getCreatedAt, Coupon::getId));
    }

    default Coupon save(Coupon row) {
        if (row.getId() == null) insert(row);
        else updateById(row);
        return row;
    }

    default int redeem(List<Long> ids) {
        return update(Wrappers.<Coupon>lambdaUpdate().in(Coupon::getId, ids)
                .eq(Coupon::isUsed, false).set(Coupon::isUsed, true));
    }
}
