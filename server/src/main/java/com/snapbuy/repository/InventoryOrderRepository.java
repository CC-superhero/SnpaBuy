package com.snapbuy.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.snapbuy.dto.Views;
import com.snapbuy.entity.InventoryOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.math.BigDecimal;
import java.time.LocalDateTime;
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

    default BigDecimal sumSimulatedPaid() {
        List<Object> totals = selectObjs(Wrappers.<InventoryOrder>query().select("COALESCE(SUM(simulated_paid), 0)"));
        if (totals.isEmpty() || totals.get(0) == null) return BigDecimal.ZERO;
        return totals.get(0) instanceof BigDecimal amount ? amount : new BigDecimal(totals.get(0).toString());
    }

    List<Views.DashboardDay> dashboardDays(@Param("from") LocalDateTime from, @Param("until") LocalDateTime until);

    List<Views.UserSpending> topUserSpending();
}
