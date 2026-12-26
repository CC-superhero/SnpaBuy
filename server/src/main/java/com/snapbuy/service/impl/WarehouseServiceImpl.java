package com.snapbuy.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snapbuy.common.BusinessException;
import com.snapbuy.dto.Requests;
import com.snapbuy.dto.Views;
import com.snapbuy.entity.InventoryItem;
import com.snapbuy.entity.InventoryOrder;
import com.snapbuy.entity.Product;
import com.snapbuy.entity.PurchaseReceipt;
import com.snapbuy.entity.UserAccount;
import com.snapbuy.repository.InventoryRepository;
import com.snapbuy.repository.PurchaseBatchRepository;
import com.snapbuy.repository.UserAccountRepository;
import com.snapbuy.service.CurrentUserService;
import com.snapbuy.service.ListingRewardService;
import com.snapbuy.service.NoticeService;
import com.snapbuy.service.OperationLogService;
import com.snapbuy.service.WarehouseService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WarehouseServiceImpl implements WarehouseService {
    private final CurrentUserService current;
    private final UserAccountRepository users;
    private final InventoryRepository inventory;
    private final NoticeService messages;
    private final OperationLogService logs;
    private final ListingRewardService rewards;
    private final PurchaseBatchRepository writer;

    public WarehouseServiceImpl(CurrentUserService current, UserAccountRepository users,
                                InventoryRepository inventory, NoticeService messages, OperationLogService logs,
                                PurchaseBatchRepository writer, ListingRewardService rewards) {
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
                new Requests.WarehouseFilter("", "", null, null, 1, null)).getRecords();
    }

    @Override
    public Views.WarehousePage warehouse(Requests.WarehouseFilter filters) {
        filters.validate();
        var result = inventory.searchWarehouse(new Page<>(filters.page(), filters.size()), current.current().getId(), filters);
        return new Views.WarehousePage(result.getRecords(), filters.page(), filters.size(), result.getTotal(), (int) result.getPages());
    }

    @Override
    @Transactional
    public Views.InventoryView listInventory(Long inventoryId, Requests.Listing request) {
        UserAccount owner = users.lockById(current.currentId()).orElseThrow();
        InventoryItem item = inventory.lockById(inventoryId).orElseThrow(() -> new BusinessException("库存不存在"));
        if (!item.getOwnerId().equals(owner.getId())) throw new BusinessException("只能上架自己的库存");
        if (!"OWNED".equals(item.getStatus())) throw new BusinessException("该库存当前不能上架");
        int quantity = request.quantity() == null ? item.getQuantity() : request.quantity();
        if (quantity < 1) throw new BusinessException("上架数量必须为正整数");
        if (quantity > item.getQuantity()) throw new BusinessException("上架数量超过当前库存");
        BigDecimal price = request.price();
        if (price == null || price.signum() <= 0 || price.scale() > 2) throw new BusinessException("售价必须是大于零且最多两位小数的金额");
        if (!"POINTS".equals(request.rewardType()) && !"COUPON".equals(request.rewardType()))
            throw new BusinessException("请选择积分或优惠券作为上架奖励");
        if (!item.isListingRewardGranted() && rewards.fee(price.multiply(BigDecimal.valueOf(quantity))).signum() <= 0)
            throw new BusinessException("当前售价和数量无法计算有效上架奖励");
        LocalDateTime listedAt = LocalDateTime.now();
        InventoryItem listed = item;
        if (quantity < item.getQuantity()) {
            item.setQuantity(item.getQuantity() - quantity);
            if (item.getListedAt() == null) item.setListedAt(listedAt);
            if (!item.isListingRewardGranted()) item.setListingRewardType(request.rewardType());
            inventory.save(item);
            listed = new InventoryItem();
            listed.setCreatedAt(item.getCreatedAt());
            listed.setOwnerId(item.getOwnerId()); listed.setProductId(item.getProductId());
            listed.setProductName(item.getProductName()); listed.setImageUrl(item.getImageUrl());
            listed.setPurchasePrice(item.getPurchasePrice()); listed.setQuantity(quantity); listed.setOrderId(item.getOrderId());
            listed.setSourceType(item.getSourceType());
            listed.setListingRewardType(item.getListingRewardType());
            listed.setListingRewardGranted(item.isListingRewardGranted());
        }
        if (!listed.isListingRewardGranted()) listed.setListingRewardType(request.rewardType());
        listed.setListingPrice(price); listed.setStatus("LISTED"); listed.setOnline(true); listed.setListedAt(listedAt);
        inventory.save(listed);
        return inventoryView(listed);
    }

    @Override
    @Transactional
    public Views.InventoryView unlistInventory(Long inventoryId) {
        Long ownerId = current.currentId();
        users.lockById(ownerId).orElseThrow(() -> new BusinessException("用户不存在"));
        InventoryItem item = inventory.lockById(inventoryId).orElseThrow(() -> new BusinessException("库存不存在"));
        if (!item.getOwnerId().equals(ownerId)) throw new BusinessException("只能下架自己的库存");
        return inventoryView(restoreListing(item));
    }

    private InventoryItem restoreListing(InventoryItem item) {
        if (!"LISTED".equals(item.getStatus())) throw new BusinessException("该库存当前不在售");
        InventoryItem owned = inventory.lockOwnedByOrder(item.getOwnerId(), item.getOrderId(), item.getSourceType()).orElse(null);
        if (owned == null) {
            item.setStatus("OWNED"); item.setOnline(false); item.setListingPrice(null); inventory.save(item);
            return item;
        }
        owned.setQuantity(owned.getQuantity() + item.getQuantity());
        owned.setOnline(false);
        owned.setListingRewardGranted(owned.isListingRewardGranted() || item.isListingRewardGranted());
        if (item.isListingRewardGranted() || owned.getListingRewardType() == null)
            owned.setListingRewardType(item.getListingRewardType());
        inventory.save(owned);
        item.setQuantity(0); item.setStatus("REMOVED"); item.setOnline(false); item.setListingPrice(null);
        inventory.save(item);
        return owned;
    }

    // 和上架保持相同的锁顺序。等待卖家锁期间库存可能已经售出或转移，必须重新校验。
    @Override
    public UserAccount lockSeller(Long inventoryId) {
        Long ownerId = inventory.findById(inventoryId).orElseThrow(() -> new BusinessException("库存不存在")).getOwnerId();
        return users.lockById(ownerId).orElseThrow(() -> new BusinessException("卖家账号不存在"));
    }

    @Override
    public Views.InventoryView inventoryView(InventoryItem item) {
        return new Views.InventoryView(item.getId(), item.getOwnerId(), item.getProductId(), item.getProductName(),
                item.getImageUrl(), item.getPurchasePrice(), item.getListingPrice(), item.getQuantity(), item.getStatus(),
                item.isOnline(), item.getCreatedAt(), item.getListedAt(), item.getUpdatedAt(), null);
    }

    @Override
    public List<Views.InventoryView> userInventory(Long userId) {
        current.requireAdmin();
        if (users.findById(userId).isEmpty()) throw new BusinessException("用户不存在");
        return inventory.findByOwnerIdOrderByCreatedAtDesc(userId).stream()
                .filter(item -> !"REMOVED".equals(item.getStatus())).map(this::inventoryView).toList();
    }

    @Override
    @Transactional
    public void transfer(Long inventoryId, Requests.Transfer request) {
        UserAccount actor = current.requireAdmin();
        UserAccount target = users.lockById(request.targetUserId()).orElseThrow(() -> new BusinessException("接收用户不存在"));
        if (target.isBanned() || target.isDeleted()) throw new BusinessException("接收用户已封禁或注销");
        InventoryItem item = inventory.lockById(inventoryId).orElseThrow(() -> new BusinessException("库存不存在"));
        if ("REMOVED".equals(item.getStatus())) throw new BusinessException("已移除库存不能转移");
        int quantity = request.quantity() == null ? item.getQuantity() : request.quantity();
        if (quantity <= 0 || quantity > item.getQuantity()) throw new BusinessException("转移数量超出当前库存");
        Long fromId = item.getOwnerId();
        if (fromId.equals(target.getId())) throw new BusinessException("接收用户不能是当前库存持有人");
        if (quantity == item.getQuantity()) {
            item.setOwnerId(target.getId());
            item.setSourceType("TRANSFER");
            item.setCreatedAt(LocalDateTime.now());
        } else {
            item.setQuantity(item.getQuantity() - quantity);
            InventoryItem moved = copy(item, target.getId(), quantity);
            moved.setSourceType("TRANSFER");
            inventory.save(moved);
        }
        messages.transferred(fromId, target.getId(), item.getProductName(), quantity);
        inventory.save(item);
        logs.log(actor, inventoryId, "转移库存", item.getProductName() + "，转移 " + quantity + " 件给 " + target.getNickname() +
                (request.reason() == null ? "" : "，原因 " + request.reason()));
    }

    @Override
    @Transactional
    public Views.InventoryView adjust(Long inventoryId, Requests.InventoryAdjustment request) {
        UserAccount actor = current.requireAdmin();
        if (request.quantity() == null || request.quantity() < 0) throw new BusinessException("库存数量不能小于零");
        InventoryItem item = inventory.lockById(inventoryId).orElseThrow(() -> new BusinessException("库存不存在"));
        if ("REMOVED".equals(item.getStatus())) throw new BusinessException("已移除库存不能调整数量");
        int previous = item.getQuantity();
        item.setQuantity(request.quantity());
        if (request.quantity() == 0) item.setStatus("REMOVED");
        inventory.save(item);
        logs.log(actor, inventoryId, "调整库存", item.getProductName() + "，数量从 " + previous + " 调整为 " + request.quantity() +
                (request.reason() == null ? "" : "，原因 " + request.reason()));
        return inventoryView(item);
    }

    @Override
    @Transactional
    public Views.InventoryView forceListing(Long inventoryId, boolean listed) {
        UserAccount actor = current.requireAdmin();
        UserAccount seller = lockSeller(inventoryId);
        InventoryItem item = inventory.lockById(inventoryId).orElseThrow(() -> new BusinessException("库存不存在"));
        if (!seller.getId().equals(item.getOwnerId())) throw new BusinessException("库存持有人已变化，请刷新后重试");
        if ("REMOVED".equals(item.getStatus())) throw new BusinessException("已移除库存不能上下架");
        int quantity = item.getQuantity();
        if (listed) {
            item.setStatus("LISTED"); item.setOnline(true);
            if (item.getListingPrice() == null) item.setListingPrice(item.getPurchasePrice());
            item.setListedAt(LocalDateTime.now());
            inventory.save(item);
        } else {
            item = restoreListing(item);
        }
        logs.log(actor, inventoryId, listed ? "强制上架" : "强制下架", item.getProductName() + "，数量 " + quantity);
        return inventoryView(item);
    }

    @Override
    @Transactional
    public void removeInventory(Long inventoryId) {
        UserAccount actor = current.requireAdmin();
        InventoryItem item = inventory.lockById(inventoryId).orElseThrow(() -> new BusinessException("库存不存在"));
        if ("REMOVED".equals(item.getStatus())) throw new BusinessException("库存已移除");
        item.setStatus("REMOVED"); item.setOnline(false);
        inventory.save(item);
        logs.log(actor, inventoryId, "移除库存", item.getProductName() + "，移除 " + item.getQuantity() + " 件");
    }

    private InventoryItem copy(InventoryItem old, Long ownerId, int quantity) {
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
        InventoryItem purchased = item;
        if (quantity < item.getQuantity()) {
            item.setQuantity(item.getQuantity() - quantity);
            inventory.save(item);
            purchased = new InventoryItem();
            purchased.setProductId(item.getProductId());
            purchased.setProductName(item.getProductName());
            purchased.setImageUrl(item.getImageUrl());
            purchased.setQuantity(quantity);
        }
        purchased.setOrderId(order.getId());
        purchased.setCreatedAt(order.getCreatedAt());
        purchased.setSourceType(order.getOrderType());
        purchased.setPurchasePrice(item.getListingPrice());
        purchased.setOwnerId(order.getBuyerId());
        purchased.setStatus("OWNED");
        purchased.setListingPrice(null);
        purchased.setListedAt(null);
        if (purchased != item) {
            purchased.setListingRewardType(item.getListingRewardType());
            purchased.setListingRewardGranted(item.isListingRewardGranted());
        }
        inventory.save(purchased);
        return purchased;
    }

    @Override
    public InventoryItem lockListing(Long inventoryId) {
        return inventory.lockById(inventoryId).orElseThrow(() -> new BusinessException("商品不存在"));
    }

    @Override
    public void receivePurchases(Product product, List<PurchaseReceipt> sales) {
        writer.insertInventory(product, sales);
    }
}
