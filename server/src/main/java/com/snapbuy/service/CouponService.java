package com.snapbuy.service;

import com.snapbuy.dto.Requests;
import com.snapbuy.dto.Views;
import com.snapbuy.entity.Coupon;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public interface CouponService {
    List<Views.CouponView> coupons();

    Views.CouponView grantCoupon(Long userId, Requests.CouponGrant request);

    void rewardListing(Long sellerId, BigDecimal fee);

    Map<Long, Coupon> loadBatch(List<Long> ids);

    BigDecimal discount(Coupon coupon, Long buyerId, BigDecimal totalPrice, BigDecimal pointsDiscount);

    void redeemBatch(List<Long> ids);
}
