package com.snapbuy.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.snapbuy.entity.InventoryOrder;
import org.apache.ibatis.annotations.Mapper;
import java.util.List;

@Mapper
public interface InventoryOrderRepository extends EntityRepository<InventoryOrder> {
    default List<InventoryOrder> findOriginalPurchases(List<Long> inventoryIds) {
        // 整批转售会复用库存 ID，排除之后产生的闲置订单。
        return selectList(Wrappers.<InventoryOrder>lambdaQuery()
                .in(InventoryOrder::getInventoryId, inventoryIds)
                .in(InventoryOrder::getOrderType, "FLASH_SALE", "LEGACY"));
    }

    default List<InventoryOrder> findByBuyerIdOrderByCreatedAtDesc(Long buyerId) {
        return selectList(Wrappers.<InventoryOrder>lambdaQuery().eq(InventoryOrder::getBuyerId, buyerId)
                .orderByDesc(InventoryOrder::getCreatedAt, InventoryOrder::getId));
    }
    default List<InventoryOrder> findAllByCreatedAtDesc() {
        return selectList(Wrappers.<InventoryOrder>lambdaQuery().orderByDesc(InventoryOrder::getCreatedAt, InventoryOrder::getId));
    }
}
