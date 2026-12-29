package com.snapbuy.modules.benefit.service;

import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.benefit.entity.Coupon;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public interface CouponService {
    List<Views.CouponView> coupons();

    Views.CouponView grantCoupon(String userId, Requests.CouponGrant request);

    void rewardListing(String sellerId, BigDecimal fee);

    Map<String, Coupon> loadBatch(List<String> ids);

    BigDecimal discount(Coupon coupon, String buyerId, BigDecimal totalPrice, BigDecimal pointsDiscount);

    void redeemBatch(List<String> ids);
}
