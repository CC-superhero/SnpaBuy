package com.snapbuy.modules.trade.service;

import com.snapbuy.modules.benefit.entity.Coupon;
import com.snapbuy.modules.order.entity.PurchaseReceipt;
import com.snapbuy.modules.product.entity.Product;
import com.snapbuy.modules.system.entity.UserAccount;
import com.snapbuy.modules.trade.entity.PaymentReservation;

import com.snapbuy.modules.trade.service.PurchaseService.Order;
import com.snapbuy.modules.trade.service.PurchaseService.Result;
import com.snapbuy.common.dto.Requests;
import java.util.List;

public interface PurchaseTransaction {
    List<Result> purchase(String productId, List<Order> orders);
    PurchaseReceipt quote(Product product, UserAccount buyer, Requests.Purchase request, Coupon coupon);
    void settleReserved(Product product, UserAccount buyer, UserAccount inviter, PaymentReservation hold);
}
