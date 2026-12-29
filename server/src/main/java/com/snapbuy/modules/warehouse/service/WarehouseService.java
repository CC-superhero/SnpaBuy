package com.snapbuy.modules.warehouse.service;

import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.warehouse.entity.InventoryItem;
import com.snapbuy.modules.order.entity.InventoryOrder;
import com.snapbuy.modules.product.entity.Product;
import com.snapbuy.modules.order.entity.PurchaseReceipt;
import com.snapbuy.modules.system.entity.UserAccount;
import java.util.List;

public interface WarehouseService {
    List<Views.WarehouseItem> warehouse();

    Views.WarehousePage warehouse(Requests.WarehouseFilter filters);

    Views.InventoryView listInventory(String inventoryId, Requests.Listing request);

    Views.InventoryView unlistInventory(String inventoryId);

    UserAccount lockSeller(String inventoryId);

    Views.InventoryView inventoryView(InventoryItem item);

    List<Views.InventoryView> userInventory(String userId);

    void transfer(String inventoryId, Requests.Transfer request);

    Views.InventoryView adjust(String inventoryId, Requests.InventoryAdjustment request);

    Views.InventoryView forceListing(String inventoryId, boolean listed);

    void removeInventory(String inventoryId);

    InventoryItem receiveSale(InventoryItem item, InventoryOrder order);

    void releaseListing(InventoryItem item, int quantity);

    InventoryItem lockListing(String inventoryId);

    void receivePurchases(Product product, List<PurchaseReceipt> sales);
}
