package com.snapbuy.modules.warehouse.mapper;

import com.snapbuy.core.persistence.EntityRepository;

import com.snapbuy.core.Codes.*;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snapbuy.common.dto.Requests.CatalogFilter;
import com.snapbuy.common.dto.Requests.WarehouseFilter;
import com.snapbuy.common.dto.Views.WarehouseItem;
import com.snapbuy.modules.warehouse.entity.InventoryItem;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface InventoryRepository extends EntityRepository<InventoryItem> {

    InventoryItem details(@Param("id") String id, @Param("lock") boolean lock);

    @Override
    default Optional<InventoryItem> findById(java.io.Serializable id) {
        return Optional.ofNullable(details(id.toString(), false));
    }

    List<InventoryItem> findByOwnerIdOrderByCreatedAtDesc(String ownerId);
    List<InventoryItem> findByStatusAndOnlineTrueOrderByListedAtDesc(StockState status);
    long countByProductId(String productId);

    default Optional<InventoryItem> lockById(String id) {
        return Optional.ofNullable(details(id, true));
    }

    record Batch(String batchId, String ownerId, String orderId, Origin sourceType, java.time.LocalDateTime receivedAt) {}
    int insertBatchRecord(@Param("row") Batch batch, @Param("actor") String actor);

    default void receiveBatch(InventoryItem item, java.time.LocalDateTime time) {
        item.setBatchId(com.baomidou.mybatisplus.core.toolkit.IdWorker.getIdStr());
        item.setReceivedAt(time.truncatedTo(java.time.temporal.ChronoUnit.MICROS));
        insertBatchRecord(new Batch(item.getBatchId(), item.getOwnerId(), item.getOrderId(), item.getSourceType(), item.getReceivedAt()),
                com.snapbuy.core.secure.utils.SecureUtil.getUserId());
    }

    default Optional<InventoryItem> lockOwnedByBatch(String ownerId, String batchId) {
        if (batchId == null) return Optional.empty();
        return Optional.ofNullable(original(ownerId, batchId));
    }

    InventoryItem original(String ownerId, String batchId);

    default InventoryItem save(InventoryItem row) {
        if (row.getId() == null) {
            if (row.getBatchId() == null) receiveBatch(row, java.time.LocalDateTime.now());
            insert(row);
        }
        else { row.markUpdated(); updateById(row); }
        return row;
    }

    default long countByStatusNot(StockState value) {
        return selectCount(Wrappers.<InventoryItem>lambdaQuery().ne(InventoryItem::getStatus, value)
                .and(q -> q.gt(InventoryItem::getQuantity, 0).or().eq(InventoryItem::getStatus, StockState.LISTED)));
    }

    Page<InventoryItem> searchMarket(Page<InventoryItem> page, @Param("buyer") String buyer, @Param("filter") CatalogFilter filter);

    Page<WarehouseItem> searchWarehouse(Page<WarehouseItem> page, @Param("owner") String owner, @Param("filter") WarehouseFilter filter);
}
