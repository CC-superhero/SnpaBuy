package com.snapbuy.modules.benefit.service;

import com.snapbuy.modules.auth.dto.AuthDtos;
import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.benefit.entity.PointsLedger;
import com.snapbuy.modules.product.entity.Product;
import com.snapbuy.modules.system.entity.UserAccount;
import java.math.BigDecimal;
import java.util.List;

public interface PointsService {
    List<Views.LedgerView> ledger();

    AuthDtos.UserView grantPoints(String userId, Requests.Grant request);

    BigDecimal rewardListing(UserAccount seller, BigDecimal fee, String productName);

    BigDecimal discount(UserAccount buyer, BigDecimal pointsToUse);

    void holdPoints(UserAccount buyer, BigDecimal amount, boolean release);

    void applyPurchase(UserAccount buyer, UserAccount inviter, Product product, BigDecimal pointsToUse,
                       BigDecimal simulatedPayable, BigDecimal rewardRate, BigDecimal inviteRate,
                       List<PointsLedger> entries);

    void saveBatch(List<PointsLedger> entries);
}
