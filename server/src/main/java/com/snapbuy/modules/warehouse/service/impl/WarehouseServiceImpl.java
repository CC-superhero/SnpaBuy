package com.snapbuy.modules.warehouse.service.impl;

import com.snapbuy.core.Codes.*;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snapbuy.common.BusinessException;
import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.warehouse.entity.InventoryItem;
import com.snapbuy.modules.order.entity.InventoryOrder;
import com.snapbuy.modules.product.entity.Product;
import com.snapbuy.modules.order.entity.PurchaseReceipt;
import com.snapbuy.modules.system.entity.UserAccount;
import com.snapbuy.modules.warehouse.mapper.InventoryRepository;
import com.snapbuy.modules.trade.mapper.PaymentRepository;
import com.snapbuy.modules.trade.mapper.PurchaseBatchRepository;
import com.snapbuy.modules.system.mapper.UserAccountRepository;
import com.snapbuy.modules.auth.service.CurrentUserService;
import com.snapbuy.modules.benefit.service.ListingRewardService;
import com.snapbuy.modules.notice.service.NoticeService;
import com.snapbuy.modules.operation.service.OperationLogService;
import com.snapbuy.modules.warehouse.service.WarehouseService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import com.snapbuy.core.logging.DiagnosticWriter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

@Service
public class WarehouseServiceImpl implements WarehouseService {
    private final CurrentUserService current;
    private final UserAccountRepository users;
    private final InventoryRepository inventory;
    private final PaymentRepository payments;
    private final NoticeService messages;
    private final OperationLogService logs;
    private final ListingRewardService rewards;
    private final PurchaseBatchRepository writer;

    private final DiagnosticWriter diagnostics;

    public WarehouseServiceImpl(DiagnosticWriter diagnostics, CurrentUserService current, UserAccountRepository users,
                                InventoryRepository inventory, NoticeService messages, OperationLogService logs,
                                PurchaseBatchRepository writer, ListingRewardService rewards, PaymentRepository payments) {
        this.diagnostics = diagnostics;
        this.payments = payments;
        this.rewards = rewards;
        this.current = current;
        this.users = users;
        this.inventory = inventory;
        this.messages = messages;
        this.logs = logs;
        this.writer = writer;
    }

    @Override
    public List<Views.WarehouseItem> warehouse() {
        return inventory.searchWarehouse(new Page<>(1, -1), current.current().getId(),
                new Requests.WarehouseFilter("", null, null, null, 1, null)).getRecords();
    }

    @Override
    public Views.WarehousePage warehouse(Requests.WarehouseFilter filters) {
        filters.validate();
        var result = inventory.searchWarehouse(new Page<>(filters.page(), filters.size()), current.current().getId(), filters);
        return new Views.WarehousePage(result.getRecords(), filters.page(), filters.size(), result.getTotal(), (int) result.getPages());
    }

    @Override
    @Transactional
    public Views.InventoryView listInventory(String inventoryId, Requests.Listing request) {
        UserAccount owner = users.lockById(current.currentId()).orElseThrow();
        InventoryItem item = inventory.lockById(inventoryId).orElseThrow(() -> new BusinessException("库存不存在"));
        if (!item.getOwnerId().equals(owner.getId())) throw new BusinessException("只能上架自己的库存");
        if (!StockState.OWNED.equals(item.getStatus()) || item.getQuantity() == 0) throw new BusinessException("该库存当前不能上架");
        int quantity = request.quantity() == null ? item.getQuantity() : request.quantity();
        if (quantity < 1) throw new BusinessException("上架数量必须为正整数");
        if (quantity > item.getQuantity()) throw new BusinessException("上架数量超过当前库存");
        BigDecimal price = request.price();
        if (price == null || price.signum() <= 0 || price.scale() > 2) throw new BusinessException("售价必须是大于零且最多两位小数的金额");
        if (!RewardKind.POINTS.equals(request.rewardType()) && !RewardKind.COUPON.equals(request.rewardType()))
            throw new BusinessException("请选择积分或优惠券作为上架奖励");
        if (!item.isListingRewardGranted() && rewards.fee(price.multiply(BigDecimal.valueOf(quantity))).signum() <= 0)
            throw new BusinessException("当前售价和数量无法计算有效上架奖励");
        var listed = createListing(item, quantity, price, request.rewardType());
        diagnostics.business(5, 11, listed.getId(), owner.getId());
        return inventoryView(listed);
    }

    private InventoryItem createListing(InventoryItem item, int quantity, BigDecimal price, RewardKind choice) {
        if (item.getStatus() != StockState.OWNED || quantity <= 0 || quantity > item.getQuantity())
            throw new BusinessException("没有可上架库存");
        item.setQuantity(item.getQuantity() - quantity);
        inventory.save(item);
        InventoryItem listed = copy(item, item.getOwnerId(), quantity);
        listed.setBatchId(item.getBatchId());
        listed.setReceivedAt(item.getReceivedAt());
        listed.setSourceType(item.getSourceType());
        listed.setListingRewardType(item.isListingRewardGranted() ? null : choice);
        listed.setListingPrice(price);
        listed.setStatus(StockState.LISTED);
        listed.setOnline(true);
        listed.setListedAt(LocalDateTime.now());
        return inventory.save(listed);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Views.InventoryView unlistInventory(String inventoryId) {
        String ownerId = current.currentId();
        users.lockById(ownerId).orElseThrow(() -> new BusinessException("用户不存在"));
        InventoryItem item = inventory.lockById(inventoryId).orElseThrow(() -> new BusinessException("库存不存在"));
        if (!item.getOwnerId().equals(ownerId)) throw new BusinessException("只能下架自己的库存");
        if (!item.isOnline()) throw new BusinessException("该库存当前不在售");
        var restored = restoreListing(item);
        diagnostics.business(5, 12, inventoryId, ownerId);
        return inventoryView(restored);
    }

    private InventoryItem restoreListing(InventoryItem item) {
        if (!StockState.LISTED.equals(item.getStatus())) throw new BusinessException("该库存当前不在售");
        // 保留原挂单行承接尚未结算的份额，只把可售部分退回原入库批次。
        boolean held = payments.hasPending(OrderKind.MARKETPLACE, item.getId());
        if (held) {
            item.setOnline(false);
            if (item.getQuantity() == 0) return inventory.save(item);
        }
        InventoryItem owned = inventory.lockOwnedByBatch(item.getOwnerId(), item.getBatchId())
                .orElseThrow(() -> new BusinessException("原入库批次不存在"));
        owned.setQuantity(Math.addExact(owned.getQuantity(), item.getQuantity()));
        owned.setStatus(StockState.OWNED);
        owned.setOnline(false);
        inventory.save(owned);
        item.setQuantity(0);
        item.setOnline(false);
        if (!held) item.setStatus(StockState.REMOVED);
        inventory.save(item);
        return owned;
    }

    @Override
    public void releaseListing(InventoryItem item, int quantity) {
        item.setQuantity(item.getQuantity() + quantity);
        if (item.isOnline()) inventory.save(item);
        else restoreListing(item);
    }

    private void requireMovable(String id) {
        if (payments.hasPending(OrderKind.MARKETPLACE, id)) throw new BusinessException("该库存有待支付订单，请结算或取消后再操作");
    }

    // 和上架保持相同的锁顺序。等待卖家锁期间库存可能已经售出或转移，必须重新校验。
    @Override
    public UserAccount lockSeller(String inventoryId) {
        String ownerId = inventory.findById(inventoryId).orElseThrow(() -> new BusinessException("库存不存在")).getOwnerId();
        return users.lockById(ownerId).orElseThrow(() -> new BusinessException("卖家账号不存在"));
    }

    @Override
    public Views.InventoryView inventoryView(InventoryItem item) {
        return new Views.InventoryView(item.getId(), item.getOwnerId(), item.getProductId(), item.getProductName(),
                item.getImageUrl(), item.getPurchasePrice(), item.getListingPrice(), item.getQuantity(), item.getStatus(),
                item.isOnline(), item.getReceivedAt(), item.getListedAt(), item.getUpdatedAt(), null);
    }

    @Override
    public List<Views.InventoryView> userInventory(String userId) {
        current.requireAdmin();
        if (users.findById(userId).isEmpty()) throw new BusinessException("用户不存在");
        return inventory.findByOwnerIdOrderByCreatedAtDesc(userId).stream()
                .filter(item -> item.getStatus() == StockState.LISTED || item.getStatus() == StockState.OWNED && item.getQuantity() > 0).map(this::inventoryView).toList();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void transfer(String inventoryId, Requests.Transfer request) {
        UserAccount actor = current.requireAdmin();
        UserAccount target = users.lockById(request.targetUserId()).orElseThrow(() -> new BusinessException("接收用户不存在"));
        if (target.isBanned() || target.isDeleted()) throw new BusinessException("接收用户已封禁或注销");
        InventoryItem item = inventory.lockById(inventoryId).orElseThrow(() -> new BusinessException("库存不存在"));
        if (StockState.REMOVED.equals(item.getStatus())) throw new BusinessException("已移除库存不能转移");
        requireMovable(inventoryId);
        if (!StockState.OWNED.equals(item.getStatus())) throw new BusinessException("请先下架再转移库存");
        int quantity = request.quantity() == null ? item.getQuantity() : request.quantity();
        if (quantity <= 0 || quantity > item.getQuantity()) throw new BusinessException("转移数量超出当前库存");
        String fromId = item.getOwnerId();
        if (fromId.equals(target.getId())) throw new BusinessException("接收用户不能是当前库存持有人");
        item.setQuantity(item.getQuantity() - quantity);
        InventoryItem moved = copy(item, target.getId(), quantity);
        moved.setSourceType(Origin.TRANSFER);
        inventory.save(moved);
        messages.transferred(fromId, target.getId(), item.getProductName(), quantity);
        inventory.save(item);
        logs.log(actor, inventoryId, AuditAction.TRANSFER, item.getProductName() + "，转移 " + quantity + " 件给 " + target.getNickname() +
                (request.reason() == null ? "" : "，原因 " + request.reason()));
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Views.InventoryView adjust(String inventoryId, Requests.InventoryAdjustment request) {
        UserAccount actor = current.requireAdmin();
        if (request.quantity() == null || request.quantity() < 0) throw new BusinessException("库存数量不能小于零");
        InventoryItem item = inventory.lockById(inventoryId).orElseThrow(() -> new BusinessException("库存不存在"));
        if (StockState.REMOVED.equals(item.getStatus())) throw new BusinessException("已移除库存不能调整数量");
        requireMovable(inventoryId);
        int previous = item.getQuantity();
        item.setQuantity(request.quantity());
        if (request.quantity() == 0) item.setStatus(StockState.REMOVED);
        inventory.save(item);
        logs.log(actor, inventoryId, AuditAction.ADJUST, item.getProductName() + "，数量从 " + previous + " 调整为 " + request.quantity() +
                (request.reason() == null ? "" : "，原因 " + request.reason()));
        return inventoryView(item);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Views.InventoryView forceListing(String inventoryId, boolean listed) {
        UserAccount actor = current.requireAdmin();
        UserAccount seller = lockSeller(inventoryId);
        InventoryItem item = inventory.lockById(inventoryId).orElseThrow(() -> new BusinessException("库存不存在"));
        if (!seller.getId().equals(item.getOwnerId())) throw new BusinessException("库存持有人已变化，请刷新后重试");
        if (StockState.REMOVED.equals(item.getStatus())) throw new BusinessException("已移除库存不能上下架");
        int quantity = item.getQuantity();
        if (listed) {
            requireMovable(inventoryId);
            item = createListing(item, quantity, item.getPurchasePrice(), null);
        } else {
            if (!item.isOnline()) throw new BusinessException("该库存当前不在售");
            item = restoreListing(item);
        }
        logs.log(actor, inventoryId, listed ? AuditAction.LIST : AuditAction.UNLIST, item.getProductName() + "，数量 " + quantity);
        return inventoryView(item);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void removeInventory(String inventoryId) {
        UserAccount actor = current.requireAdmin();
        InventoryItem item = inventory.lockById(inventoryId).orElseThrow(() -> new BusinessException("库存不存在"));
        if (StockState.REMOVED.equals(item.getStatus())) throw new BusinessException("库存已移除");
        requireMovable(inventoryId);
        int removed = item.getQuantity();
        item.setQuantity(0);
        item.setStatus(StockState.REMOVED); item.setOnline(false);
        inventory.save(item);
        logs.log(actor, inventoryId, AuditAction.REMOVE, item.getProductName() + "，移除 " + removed + " 件");
    }

    private InventoryItem copy(InventoryItem old, String ownerId, int quantity) {
        InventoryItem item = new InventoryItem(); item.setOwnerId(ownerId); item.setProductId(old.getProductId());
        item.setOrderId(old.getOrderId());
        item.setProductName(old.getProductName()); item.setImageUrl(old.getImageUrl()); item.setPurchasePrice(old.getPurchasePrice());
        item.setListingPrice(old.getListingPrice()); item.setQuantity(quantity); item.setStatus(old.getStatus());
        item.setOnline(old.isOnline()); item.setListedAt(old.getListedAt());
        item.setListingRewardType(old.getListingRewardType()); item.setListingRewardGranted(old.isListingRewardGranted()); return item;
    }

    @Override
    public InventoryItem receiveSale(InventoryItem item, InventoryOrder order) {
        int quantity = order.getQuantity();
        item.setQuantity(item.getQuantity() - quantity);
        if (item.getQuantity() == 0 && !payments.hasPending(OrderKind.MARKETPLACE, item.getId())) {
            item.setStatus(StockState.REMOVED);
            item.setOnline(false);
        }
        inventory.save(item);
        InventoryItem purchased = new InventoryItem();
        purchased.setProductId(item.getProductId());
        purchased.setProductName(item.getProductName());
        purchased.setImageUrl(item.getImageUrl());
        purchased.setQuantity(quantity);
        purchased.setOrderId(order.getId());
        purchased.setSourceType(Origin.valueOf(order.getOrderType().name()));
        purchased.setPurchasePrice(item.getListingPrice());
        purchased.setOwnerId(order.getBuyerId());
        purchased.setStatus(StockState.OWNED);
        purchased.setListingPrice(null);
        purchased.setListedAt(null);
        purchased.setListingRewardType(null);
        purchased.setListingRewardGranted(false);
        inventory.receiveBatch(purchased, order.getCreatedAt());
        inventory.save(purchased);
        return purchased;
    }

    @Override
    public InventoryItem lockListing(String inventoryId) {
        return inventory.lockById(inventoryId).orElseThrow(() -> new BusinessException("商品不存在"));
    }

    @Override
    public void receivePurchases(Product product, List<PurchaseReceipt> sales) {
        writer.insertInventory(product, sales);
    }
}
