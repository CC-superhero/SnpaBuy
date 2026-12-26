package com.snapbuy.service;

import com.snapbuy.service.PurchaseService.Order;
import com.snapbuy.service.PurchaseService.Result;
import java.util.List;

public interface PurchaseTransaction {
    List<Result> purchase(Long productId, List<Order> orders);
}
