package com.snapbuy.modules.trade.controller;

import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.trade.service.MarketService;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class MarketController {
    private final MarketService service;

    public MarketController(MarketService service) {
        this.service = service;
    }

    @PostMapping("/market")
    public List<Views.InventoryView> list() {
        return service.marketplace();
    }

    @PostMapping("/market/page")
    public Views.MarketPage page(@RequestBody Requests.CatalogFilter filters) {
        return service.marketplace(filters);
    }

    @PostMapping("/market/detail")
    public Views.InventoryView get(@Valid @RequestBody Requests.Id request) {
        return service.marketItem(request.id());
    }

    @PostMapping("/market/buy")
    public Views.InventoryView buy(@Valid @RequestBody Requests.Target<BuyRequest> request) {
        return service.buyListing(request.id(), request.data().expectedUpdatedAt(), request.data().quantity());
    }

    public record BuyRequest(LocalDateTime expectedUpdatedAt, BigDecimal quantity) { }
}
