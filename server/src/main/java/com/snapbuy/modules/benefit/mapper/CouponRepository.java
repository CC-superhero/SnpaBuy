package com.snapbuy.modules.benefit.mapper;

import com.snapbuy.core.persistence.EntityRepository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.snapbuy.modules.benefit.entity.Coupon;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CouponRepository extends EntityRepository<Coupon> {
    default List<Coupon> findByOwnerIdOrderByCreatedAtDesc(String ownerId) {
        return selectList(Wrappers.<Coupon>lambdaQuery().eq(Coupon::getOwnerId, ownerId)
                .orderByDesc(Coupon::getCreatedAt, Coupon::getId));
    }

    default Coupon save(Coupon row) {
        if (row.getId() == null) insert(row);
        else updateById(row);
        return row;
    }

    default int redeem(List<String> ids) {
        return update(Wrappers.<Coupon>lambdaUpdate().in(Coupon::getId, ids)
                .eq(Coupon::isUsed, false).set(Coupon::isUsed, true));
    }

    default int release(String id, String buyerId) {
        return update(Wrappers.<Coupon>lambdaUpdate().eq(Coupon::getId, id).eq(Coupon::getOwnerId, buyerId)
                .eq(Coupon::isUsed, true).set(Coupon::isUsed, false));
    }
}
