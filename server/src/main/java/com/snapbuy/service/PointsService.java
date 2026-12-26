package com.snapbuy.service;

import com.snapbuy.dto.AuthDtos;
import com.snapbuy.dto.Requests;
import com.snapbuy.dto.Views;
import com.snapbuy.entity.PointsLedger;
import com.snapbuy.entity.Product;
import com.snapbuy.entity.UserAccount;
import java.math.BigDecimal;
import java.util.List;

public interface PointsService {
    List<Views.LedgerView> ledger();

    AuthDtos.UserView grantPoints(Long userId, Requests.Grant request);

    BigDecimal rewardListing(UserAccount seller, BigDecimal fee, String productName);

    BigDecimal discount(UserAccount buyer, BigDecimal pointsToUse);

    void applyPurchase(UserAccount buyer, UserAccount inviter, Product product, BigDecimal pointsToUse,
                       BigDecimal simulatedPayable, BigDecimal rewardRate, BigDecimal inviteRate,
                       List<PointsLedger> entries);

    void saveBatch(List<PointsLedger> entries);
}
