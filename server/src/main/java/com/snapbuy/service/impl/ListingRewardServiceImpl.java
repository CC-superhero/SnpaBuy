package com.snapbuy.service.impl;

import com.snapbuy.entity.InventoryItem;
import com.snapbuy.entity.UserAccount;
import com.snapbuy.repository.InventoryRepository;
import com.snapbuy.service.CouponService;
import com.snapbuy.service.ListingRewardService;
import com.snapbuy.service.PointsService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Service;

@Service
public class ListingRewardServiceImpl implements ListingRewardService {
    private final InventoryRepository inventory;
    private final PointsService points;
    private final CouponService coupons;

    public ListingRewardServiceImpl(InventoryRepository inventory, PointsService points, CouponService coupons) {
        this.inventory = inventory;
        this.points = points;
        this.coupons = coupons;
    }

    @Override
    public BigDecimal fee(BigDecimal amount) {
        return amount.multiply(new BigDecimal("0.01")).setScale(2, RoundingMode.HALF_UP);
    }

    // 调用方已按顺序锁住卖家和在售库存，在库存过户前按原订单判定。
    @Override
    public Reward grantFirstSale(UserAccount seller, InventoryItem item, BigDecimal amount) {
        Long sellerId = seller.getId();
        if (!item.isListingRewardGranted()) {
            // 兼容修复前已经拆分、但只有部分库存记过首奖的批次。
            inventory.lockRewardedByOrder(sellerId, item.getOrderId()).ifPresent(granted -> {
                item.setListingRewardGranted(true);
                item.setListingRewardType(granted.getListingRewardType());
                inventory.markOrderRewarded(item);
            });
        }
        if (item.isListingRewardGranted() || item.getListingRewardType() == null) return null;
        BigDecimal value = fee(amount);
        if (value.signum() <= 0) return null;
        boolean asPoints = "POINTS".equals(item.getListingRewardType());
        if (asPoints) value = points.rewardListing(seller, value, item.getProductName());
        else coupons.rewardListing(sellerId, value);
        item.setListingRewardGranted(true);
        inventory.markOrderRewarded(item);
        return new Reward(asPoints, value);
    }
}
