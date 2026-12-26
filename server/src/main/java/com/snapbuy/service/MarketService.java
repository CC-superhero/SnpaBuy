package com.snapbuy.service;

import com.snapbuy.dto.Requests;
import com.snapbuy.dto.Views;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface MarketService {
    List<Views.InventoryView> marketplace();

    Views.MarketPage marketplace(Requests.CatalogFilter filters);

    Views.InventoryView marketItem(Long inventoryId);

    Views.InventoryView buyListing(Long inventoryId, LocalDateTime expectedUpdatedAt, BigDecimal requested);
}
