package com.snapbuy.modules.trade.controller;

import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.trade.service.PurchaseService;
import jakarta.validation.Valid;
import java.util.concurrent.CompletableFuture;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class PurchaseController {
    private final PurchaseService service;

    public PurchaseController(PurchaseService service) {
        this.service = service;
    }

    @PostMapping("/user/products/purchase")
    public CompletableFuture<Views.PurchaseView> purchase(@Valid @RequestBody Requests.Target<Requests.Purchase> request) {
        return service.submitPurchase(request.id(), request.data());
    }
}
