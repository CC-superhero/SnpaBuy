package com.snapbuy.modules.benefit.service;

import com.snapbuy.modules.system.entity.UserAccount;
import java.math.BigDecimal;

public interface ListingRewardService {
    record Reward(boolean points, BigDecimal amount) {}

    BigDecimal fee(BigDecimal amount);

    Reward grantFirstSale(UserAccount seller, String acquisitionId, com.snapbuy.core.Codes.RewardKind reward,
                          com.snapbuy.modules.order.entity.InventoryOrder sale);
}
