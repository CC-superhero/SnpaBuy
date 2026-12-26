package com.snapbuy.service;

import com.snapbuy.dto.Requests;
import com.snapbuy.dto.Views;
import com.snapbuy.entity.InventoryItem;
import com.snapbuy.entity.InventoryOrder;
import com.snapbuy.entity.Product;
import com.snapbuy.entity.PurchaseReceipt;
import java.util.List;
import java.util.Map;

public interface OrderService {
    List<Views.OrderView> orders();

    List<Views.AdminOrderView> adminOrders(Requests.AdminOrderFilter filter);

    Map<Long, InventoryOrder> originalPurchases(List<PurchaseReceipt> receipts);

    InventoryOrder marketplaceOrder(InventoryItem item, Long buyerId, int quantity);

    void saveMarketplaceOrder(InventoryOrder order, Long inventoryId);

    void assignOrderIds(List<PurchaseReceipt> sales);

    void savePurchases(Product product, List<PurchaseReceipt> sales);
}
