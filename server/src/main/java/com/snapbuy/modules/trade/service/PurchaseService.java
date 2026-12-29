package com.snapbuy.modules.trade.service;

import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import java.util.concurrent.CompletableFuture;

public interface PurchaseService {
    record Order(String buyerId, Requests.Purchase request, CompletableFuture<Views.PurchaseView> reply) {}

    record Result(Views.PurchaseView view, RuntimeException error) {}

    Views.PurchaseView purchase(String productId, Requests.Purchase request);

    CompletableFuture<Views.PurchaseView> submitPurchase(String productId, Requests.Purchase request);
}
