package com.snapbuy.modules.trade.service;

import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.warehouse.entity.InventoryItem;
import com.snapbuy.modules.system.entity.UserAccount;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface MarketService {
    List<Views.InventoryView> marketplace();

    Views.MarketPage marketplace(Requests.CatalogFilter filters);

    Views.InventoryView marketItem(String inventoryId);

    Views.InventoryView buyListing(String inventoryId, LocalDateTime expectedUpdatedAt, BigDecimal requested);

    Views.InventoryView settleListing(InventoryItem item, UserAccount seller, UserAccount buyer, int quantity, String paymentId);
}
