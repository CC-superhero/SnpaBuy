package com.snapbuy.service;

import com.snapbuy.dto.Requests;
import com.snapbuy.dto.Views;
import java.util.concurrent.CompletableFuture;

public interface PurchaseService {
    record Order(Long buyerId, Requests.Purchase request, CompletableFuture<Views.PurchaseView> reply) {}

    record Result(Views.PurchaseView view, RuntimeException error) {}

    Views.PurchaseView purchase(Long productId, Requests.Purchase request);

    CompletableFuture<Views.PurchaseView> submitPurchase(Long productId, Requests.Purchase request);
}
