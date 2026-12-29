package com.snapbuy.modules.trade.mapper;

import com.snapbuy.modules.benefit.entity.PointsLedger;
import com.snapbuy.modules.notice.entity.Notice;
import com.snapbuy.modules.order.entity.InventoryOrder;
import com.snapbuy.modules.order.entity.PurchaseReceipt;
import com.snapbuy.modules.product.entity.Product;
import com.snapbuy.modules.system.entity.UserAccount;

import com.snapbuy.modules.trade.mapper.PurchaseBatchRepository.Key;
import org.apache.ibatis.annotations.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Mapper
public interface PurchaseBatchMapper {
    @MapKey("id")
    Map<String, UserAccount> lockAccounts(@Param("ids") List<String> ids);
    List<PurchaseReceipt> findReceipts(@Param("keys") List<Key> keys);
    int updateBalances(@Param("ids") List<String> ids, @Param("delta") BigDecimal delta, @Param("actor") String actor);
    int insertBatches(@Param("orders") List<PurchaseReceipt> orders);
    int insertInventory(@Param("product") Product product, @Param("orders") List<PurchaseReceipt> orders);
    int insertReceipts(@Param("product") Product product, @Param("orders") List<PurchaseReceipt> orders);
    int insertOrders(@Param("orders") List<InventoryOrder> orders);
    int insertNotices(@Param("notices") List<Notice> notices);
    int insertLedger(@Param("entries") List<PointsLedger> entries);
}
