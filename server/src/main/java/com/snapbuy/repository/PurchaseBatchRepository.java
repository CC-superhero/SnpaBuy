package com.snapbuy.repository;

import com.snapbuy.entity.*;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.*;

@Repository
public class PurchaseBatchRepository {
    private final PurchaseBatchMapper mapper;

    public PurchaseBatchRepository(PurchaseBatchMapper mapper) { this.mapper = mapper; }

    public record Key(Long buyerId, String requestId) {}

    public Map<Long, UserAccount> lockAccounts(List<Long> ids) {
        return mapper.lockAccounts(ids);
    }

    public List<PurchaseReceipt> receipts(List<Key> keys) {
        // 限制复合 IN 的长度，避免大批次在数据库中生成昂贵的范围查询计划。
        List<PurchaseReceipt> matches = new ArrayList<>();
        for (int start = 0; start < keys.size(); start += 96) {
            matches.addAll(mapper.findReceipts(keys.subList(start, Math.min(start + 96, keys.size()))));
        }
        return matches;
    }

    public void updateBalances(List<PointsLedger> entries) {
        Map<Long, BigDecimal> changes = new HashMap<>();
        for (var entry : entries) changes.merge(entry.getOwnerId(), entry.getChangeAmount(), BigDecimal::add);
        Map<BigDecimal, List<Long>> groups = new HashMap<>();
        changes.forEach((id, delta) -> groups.computeIfAbsent(delta, key -> new ArrayList<>()).add(id));
        groups.forEach((delta, ids) -> {
            if (delta.signum() == 0) return;
            int updated = mapper.updateBalances(ids, delta);
            if (updated != ids.size()) throw new DataRetrievalFailureException("积分更新数量不匹配");
        });
    }

    public void insertInventory(Product product, List<PurchaseReceipt> sales) {
        int count = mapper.insertInventory(product, sales);
        if (count != sales.size() || sales.stream().anyMatch(s -> s.getInventoryId() == null))
            throw new DataRetrievalFailureException("仓库主键数量不匹配");
    }

    public void insertOrders(List<InventoryOrder> orders) {
        verify(mapper.insertOrders(orders), orders.size());
    }

    public void insertReceipts(List<PurchaseReceipt> receipts) {
        verify(mapper.insertReceipts(receipts), receipts.size());
    }

    public void insertNotices(List<Notice> notices) {
        verify(mapper.insertNotices(notices), notices.size());
    }

    public void insertLedger(List<PointsLedger> entries) {
        verify(mapper.insertLedger(entries), entries.size());
    }

    private void verify(int inserted, int expected) {
        if (inserted != expected) throw new DataRetrievalFailureException("抢购批量写入数量不匹配");
    }
}
