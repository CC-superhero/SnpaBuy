package com.snapbuy.modules.benefit.service.impl;

import com.snapbuy.core.Codes.*;

import com.snapbuy.modules.order.entity.InventoryOrder;
import com.snapbuy.modules.system.entity.UserAccount;
import com.snapbuy.modules.order.mapper.InventoryOrderRepository;
import com.snapbuy.modules.benefit.service.CouponService;
import com.snapbuy.modules.benefit.service.ListingRewardService;
import com.snapbuy.modules.benefit.service.PointsService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import com.snapbuy.core.logging.DiagnosticWriter;
import org.springframework.stereotype.Service;

@Service
public class ListingRewardServiceImpl implements ListingRewardService {
    private final InventoryOrderRepository orders;
    private final PointsService points;
    private final CouponService coupons;

    private final DiagnosticWriter diagnostics;

    public ListingRewardServiceImpl(DiagnosticWriter diagnostics, InventoryOrderRepository orders, PointsService points, CouponService coupons) {
        this.diagnostics = diagnostics;
        this.orders = orders;
        this.points = points;
        this.coupons = coupons;
    }

    @Override
    public BigDecimal fee(BigDecimal amount) {
        return amount.multiply(new BigDecimal("0.01")).setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public Reward grantFirstSale(UserAccount seller, String acquisitionId, RewardKind reward,
                                 InventoryOrder sale) {
        if (acquisitionId == null || reward == null) return null;
        BigDecimal value = fee(sale.getAmount());
        if (value.signum() <= 0) return null;
        // 同一取得订单的所有拆分、转入批次共用一次资格，与买家新订单相互独立。
        if (orders.claimReward(acquisitionId, sale.getId(), sale.getBuyerId()) != 1) return null;
        boolean asPoints = reward == RewardKind.POINTS;
        if (asPoints) value = points.rewardListing(seller, value, sale.getProductName());
        else coupons.rewardListing(seller.getId(), value);
        diagnostics.business(1, 13, sale.getId(), sale.getBuyerId());
        return new Reward(asPoints, value);
    }
}
