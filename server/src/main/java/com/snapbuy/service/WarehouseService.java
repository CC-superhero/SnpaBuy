package com.snapbuy.service;

import com.snapbuy.dto.Requests;
import com.snapbuy.dto.Views;
import com.snapbuy.entity.InventoryItem;
import com.snapbuy.entity.InventoryOrder;
import com.snapbuy.entity.Product;
import com.snapbuy.entity.PurchaseReceipt;
import com.snapbuy.entity.UserAccount;
import java.util.List;

public interface WarehouseService {
    List<Views.WarehouseItem> warehouse();

    Views.WarehousePage warehouse(Requests.WarehouseFilter filters);

    Views.InventoryView listInventory(Long inventoryId, Requests.Listing request);

    Views.InventoryView unlistInventory(Long inventoryId);

    UserAccount lockSeller(Long inventoryId);

    Views.InventoryView inventoryView(InventoryItem item);

    List<Views.InventoryView> userInventory(Long userId);

    void transfer(Long inventoryId, Requests.Transfer request);

    Views.InventoryView adjust(Long inventoryId, Requests.InventoryAdjustment request);

    Views.InventoryView forceListing(Long inventoryId, boolean listed);

    void removeInventory(Long inventoryId);

    InventoryItem receiveSale(InventoryItem item, InventoryOrder order);

    InventoryItem lockListing(Long inventoryId);

    void receivePurchases(Product product, List<PurchaseReceipt> sales);
}
