package com.snapbuy.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snapbuy.dto.Requests.CatalogFilter;
import com.snapbuy.dto.Requests.WarehouseFilter;
import com.snapbuy.dto.Views.WarehouseItem;
import com.snapbuy.entity.InventoryItem;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface InventoryRepository extends EntityRepository<InventoryItem> {
    int backfillSources();

    default List<InventoryItem> findByOwnerIdOrderByCreatedAtDesc(Long ownerId) {
        return selectList(Wrappers.<InventoryItem>lambdaQuery().eq(InventoryItem::getOwnerId, ownerId)
                .orderByDesc(InventoryItem::getCreatedAt, InventoryItem::getId));
    }

    default Optional<InventoryItem> lockById(Long id) {
        return Optional.ofNullable(selectOne(Wrappers.<InventoryItem>lambdaQuery().eq(InventoryItem::getId, id).last("FOR UPDATE")));
    }

    default Optional<InventoryItem> lockOwnedByOrder(Long ownerId, Long orderId, String sourceType) {
        if (orderId == null) return Optional.empty();
        return Optional.ofNullable(selectOne(Wrappers.<InventoryItem>lambdaQuery().eq(InventoryItem::getOwnerId, ownerId)
                .eq(InventoryItem::getOrderId, orderId).eq(InventoryItem::getStatus, "OWNED")
                .eq(sourceType != null, InventoryItem::getSourceType, sourceType)
                .isNull(sourceType == null, InventoryItem::getSourceType)
                .last("LIMIT 1 FOR UPDATE")));
    }

    default Optional<InventoryItem> lockRewardedByOrder(Long ownerId, Long orderId) {
        if (orderId == null) return Optional.empty();
        return Optional.ofNullable(selectOne(Wrappers.<InventoryItem>lambdaQuery()
                .eq(InventoryItem::getOrderId, orderId).eq(InventoryItem::getOwnerId, ownerId)
                .eq(InventoryItem::isListingRewardGranted, true).last("LIMIT 1 FOR UPDATE")));
    }

    default void markOrderRewarded(InventoryItem item) {
        // 仅同步首奖状态，不改变其他挂单的报价时间。
        update(null, Wrappers.<InventoryItem>lambdaUpdate()
                .eq(InventoryItem::getOwnerId, item.getOwnerId())
                .eq(item.getOrderId() != null, InventoryItem::getOrderId, item.getOrderId())
                .eq(item.getOrderId() == null, InventoryItem::getId, item.getId())
                .in(InventoryItem::getStatus, "OWNED", "LISTED")
                .set(InventoryItem::isListingRewardGranted, true)
                .set(InventoryItem::getListingRewardType, item.getListingRewardType()));
    }

    default InventoryItem save(InventoryItem row) {
        if (row.getId() == null) insert(row);
        else { row.markUpdated(); updateById(row); }
        return row;
    }

    default List<InventoryItem> findByStatusOrderByCreatedAtDesc(String status) {
        return selectList(Wrappers.<InventoryItem>lambdaQuery().eq(InventoryItem::getStatus, status).orderByDesc(InventoryItem::getCreatedAt));
    }

    default List<InventoryItem> findByStatusAndOnlineTrueOrderByListedAtDesc(String status) {
        return selectList(Wrappers.<InventoryItem>lambdaQuery().eq(InventoryItem::getStatus, status)
                .eq(InventoryItem::isOnline, true).orderByDesc(InventoryItem::getListedAt));
    }

    default long countByProductId(Long value) {
        return selectCount(Wrappers.<InventoryItem>lambdaQuery().eq(InventoryItem::getProductId, value));
    }

    default long countByStatusNot(String value) {
        return selectCount(Wrappers.<InventoryItem>lambdaQuery().ne(InventoryItem::getStatus, value));
    }

    Page<InventoryItem> searchMarket(Page<InventoryItem> page, @Param("buyer") Long buyer, @Param("filter") CatalogFilter filter);

    Page<WarehouseItem> searchWarehouse(Page<WarehouseItem> page, @Param("owner") Long owner, @Param("filter") WarehouseFilter filter);
}
