package com.snapbuy.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snapbuy.common.BusinessException;
import com.snapbuy.dto.Requests;
import com.snapbuy.dto.Views;
import com.snapbuy.entity.InventoryItem;
import com.snapbuy.entity.InventoryOrder;
import com.snapbuy.entity.UserAccount;
import com.snapbuy.repository.InventoryRepository;
import com.snapbuy.repository.UserAccountRepository;
import com.snapbuy.service.CurrentUserService;
import com.snapbuy.service.ListingRewardService;
import com.snapbuy.service.MarketService;
import com.snapbuy.service.NoticeService;
import com.snapbuy.service.OrderService;
import com.snapbuy.service.WarehouseService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MarketServiceImpl implements MarketService {
    private final CurrentUserService current;
    private final UserAccountRepository users;
    private final InventoryRepository inventory;
    private final WarehouseService warehouse;
    private final NoticeService messages;
    private final OrderService orders;
    private final ListingRewardService rewards;

    public MarketServiceImpl(CurrentUserService current, UserAccountRepository users,
                             InventoryRepository inventory, WarehouseService warehouse, NoticeService messages,
                             OrderService orders, ListingRewardService rewards) {
        this.current = current;
        this.users = users;
        this.inventory = inventory;
        this.warehouse = warehouse;
        this.messages = messages;
        this.orders = orders;
        this.rewards = rewards;
    }

    @Override
    public List<Views.InventoryView> marketplace() {
        Long buyerId = current.current().getId();
        return inventory.findByStatusAndOnlineTrueOrderByListedAtDesc("LISTED").stream()
                .filter(item -> !item.getOwnerId().equals(buyerId))
                .map(warehouse::inventoryView).toList();
    }

    @Override
    public Views.MarketPage marketplace(Requests.CatalogFilter filters) {
        filters.validate();
        var result = inventory.searchMarket(new Page<>(filters.page(), 6), current.current().getId(), filters);
        return new Views.MarketPage(result.getRecords().stream().map(warehouse::inventoryView).toList(), filters.page(),
                (int) result.getSize(), result.getTotal(), (int) result.getPages());
    }

    @Override
    public Views.InventoryView marketItem(Long inventoryId) {
        UserAccount buyer = current.current();
        InventoryItem item = inventory.findById(inventoryId).orElseThrow(() -> new BusinessException("商品不存在"));
        if (!"LISTED".equals(item.getStatus()) || !item.isOnline() || item.getOwnerId().equals(buyer.getId()))
            throw new BusinessException("商品已下架或无法购买");
        return marketView(item);
    }

    private Views.InventoryView marketView(InventoryItem item) {
        Views.InventoryView view = warehouse.inventoryView(item);
        String sellerNickname = users.findById(item.getOwnerId()).map(UserAccount::getNickname).orElse("卖家");
        return new Views.InventoryView(view.id(), view.ownerId(), view.productId(), view.productName(), view.imageUrl(),
                view.purchasePrice(), view.listingPrice(), view.quantity(), view.status(), view.online(),
                view.createdAt(), view.listedAt(), view.updatedAt(), sellerNickname);
    }

    @Override
    @Transactional
    public Views.InventoryView buyListing(Long inventoryId, LocalDateTime expectedUpdatedAt, BigDecimal requested) {
        // 兼容原先一次购买一件的请求，拒绝小数及超出整数范围的数量。
        int quantity;
        try { quantity = requested == null ? 1 : requested.intValueExact(); }
        catch (ArithmeticException ex) { throw new BusinessException("购买数量必须为正整数"); }
        if (quantity < 1) throw new BusinessException("购买数量必须为正整数");
        if (expectedUpdatedAt == null) throw new BusinessException("请刷新商品信息后再确认购买");
        UserAccount buyer = current.current();
        UserAccount seller = warehouse.lockSeller(inventoryId);
        InventoryItem item = warehouse.lockListing(inventoryId);
        if (!seller.getId().equals(item.getOwnerId()) || !expectedUpdatedAt.equals(item.getUpdatedAt()))
            throw new BusinessException("商品信息已变化，请刷新后重新确认");
        if (!"LISTED".equals(item.getStatus()) || !item.isOnline()) throw new BusinessException("商品已不在售");
        if (item.getOwnerId().equals(buyer.getId())) throw new BusinessException("不能购买自己上架的商品");
        if (quantity > item.getQuantity()) throw new BusinessException("购买数量超过当前库存");
        InventoryOrder order = orders.marketplaceOrder(item, buyer.getId(), quantity);
        var reward = rewards.grantFirstSale(seller, item, order.getAmount());
        InventoryItem purchased = warehouse.receiveSale(item, order);
        orders.saveMarketplaceOrder(order, purchased.getId());
        messages.sold(order, buyer.getNickname(), reward);
        return warehouse.inventoryView(purchased);
    }
}
