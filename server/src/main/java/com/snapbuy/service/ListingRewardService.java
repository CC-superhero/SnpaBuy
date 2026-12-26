package com.snapbuy.service;

import com.snapbuy.entity.InventoryItem;
import com.snapbuy.entity.UserAccount;
import java.math.BigDecimal;

public interface ListingRewardService {
    record Reward(boolean points, BigDecimal amount) {}

    BigDecimal fee(BigDecimal amount);

    Reward grantFirstSale(UserAccount seller, InventoryItem item, BigDecimal amount);
}
