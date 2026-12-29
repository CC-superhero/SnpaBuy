package com.snapbuy.modules.order.mapper;

import com.snapbuy.core.persistence.EntityRepository;

import com.snapbuy.core.Codes.*;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.snapbuy.common.dto.Views;
import com.snapbuy.common.dto.Requests;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snapbuy.modules.order.entity.InventoryOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface InventoryOrderRepository extends EntityRepository<InventoryOrder> {
    List<InventoryOrder> findOriginalPurchases(@Param("ids") List<String> ids);
    InventoryOrder details(String id);

    @Override
    default java.util.Optional<InventoryOrder> findById(java.io.Serializable id) {
        return java.util.Optional.ofNullable(details(id.toString()));
    }

    int insertMarketTrade(InventoryOrder order, com.snapbuy.modules.warehouse.entity.InventoryItem item);
    String paymentTrade(String paymentId);

    Page<InventoryOrder> search(Page<InventoryOrder> page, @Param("buyer") String buyer,
                                @Param("id") String id, @Param("filter") Requests.AdminOrderFilter filter);

    @org.apache.ibatis.annotations.Update("""
        update inventory_orders set first_reward_order_id = #{sale}, updated_by = #{actor}, updated_at = current_timestamp(6)
        where id = #{acquisition} and first_reward_order_id is null and is_delete = 0
        """)
    int claimReward(String acquisition, String sale, String actor);

    default BigDecimal sumSimulatedPaid() {
        List<Object> totals = selectObjs(Wrappers.<InventoryOrder>query().select("COALESCE(SUM(simulated_paid), 0)"));
        if (totals.isEmpty() || totals.get(0) == null) return BigDecimal.ZERO;
        return totals.get(0) instanceof BigDecimal amount ? amount : new BigDecimal(totals.get(0).toString());
    }

    List<Views.DashboardDay> dashboardDays(@Param("from") LocalDateTime from, @Param("until") LocalDateTime until);

    List<Views.UserSpending> topUserSpending();
}
