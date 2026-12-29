package com.snapbuy.modules.order.service;

import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.warehouse.entity.InventoryItem;
import com.snapbuy.modules.order.entity.InventoryOrder;
import com.snapbuy.modules.product.entity.Product;
import com.snapbuy.modules.order.entity.PurchaseReceipt;
import java.util.List;
import java.util.Map;

public interface OrderService {
    Views.OrderPage<Views.OrderView> orders(Requests.OrderFilter filter);

    Views.OrderPage<Views.AdminOrderView> adminOrders(Requests.AdminOrderFilter filter);

    Map<String, InventoryOrder> originalPurchases(List<PurchaseReceipt> receipts);

    InventoryOrder marketplaceOrder(InventoryItem item, String buyerId, int quantity);

    void saveMarketplaceOrder(InventoryOrder order, InventoryItem item);

    void assignOrderIds(List<PurchaseReceipt> sales);

    void savePurchases(Product product, List<PurchaseReceipt> sales);
}
