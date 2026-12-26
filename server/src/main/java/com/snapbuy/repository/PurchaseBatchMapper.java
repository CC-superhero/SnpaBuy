package com.snapbuy.repository;

import com.snapbuy.entity.*;
import com.snapbuy.repository.PurchaseBatchRepository.Key;
import org.apache.ibatis.annotations.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Mapper
public interface PurchaseBatchMapper {
    @MapKey("id")
    Map<Long, UserAccount> lockAccounts(@Param("ids") List<Long> ids);
    List<PurchaseReceipt> findReceipts(@Param("keys") List<Key> keys);
    int updateBalances(@Param("ids") List<Long> ids, @Param("delta") BigDecimal delta);
    int insertInventory(@Param("product") Product product, @Param("orders") List<PurchaseReceipt> orders);
    int insertReceipts(@Param("orders") List<PurchaseReceipt> orders);
    int insertOrders(@Param("orders") List<InventoryOrder> orders);
    int insertNotices(@Param("notices") List<Notice> notices);
    int insertLedger(@Param("entries") List<PointsLedger> entries);
}
