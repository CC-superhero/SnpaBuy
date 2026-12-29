package com.snapbuy.modules.trade.service.impl;

import com.snapbuy.core.Codes.*;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snapbuy.common.BusinessException;
import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.warehouse.entity.InventoryItem;
import com.snapbuy.modules.order.entity.InventoryOrder;
import com.snapbuy.modules.system.entity.UserAccount;
import com.snapbuy.modules.warehouse.mapper.InventoryRepository;
import com.snapbuy.modules.trade.mapper.PaymentRepository;
import com.snapbuy.modules.system.mapper.UserAccountRepository;
import com.snapbuy.modules.auth.service.CurrentUserService;
import com.snapbuy.modules.benefit.service.ListingRewardService;
import com.snapbuy.modules.trade.service.MarketService;
import com.snapbuy.modules.notice.service.NoticeService;
import com.snapbuy.modules.order.service.OrderService;
import com.snapbuy.modules.warehouse.service.WarehouseService;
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
    private final PaymentRepository payments;
    private final WarehouseService warehouse;
    private final NoticeService messages;
    private final OrderService orders;
    private final ListingRewardService rewards;

    public MarketServiceImpl(CurrentUserService current, UserAccountRepository users,
                             InventoryRepository inventory, WarehouseService warehouse, NoticeService messages,
                             OrderService orders, ListingRewardService rewards, PaymentRepository payments) {
        this.payments = payments;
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
        String buyerId = current.current().getId();
        return inventory.findByStatusAndOnlineTrueOrderByListedAtDesc(StockState.LISTED).stream()
                .filter(item -> item.getQuantity() > 0 && !item.getOwnerId().equals(buyerId))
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
    public Views.InventoryView marketItem(String inventoryId) {
        UserAccount buyer = current.current();
        InventoryItem item = inventory.findById(inventoryId).orElseThrow(() -> new BusinessException("商品不存在"));
        if (!StockState.LISTED.equals(item.getStatus()) || !item.isOnline() || item.getQuantity() <= 0 || item.getOwnerId().equals(buyer.getId()))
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
    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Views.InventoryView buyListing(String inventoryId, LocalDateTime expectedUpdatedAt, BigDecimal requested) {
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
        if (!StockState.LISTED.equals(item.getStatus()) || !item.isOnline()) throw new BusinessException("商品已不在售");
        if (item.getOwnerId().equals(buyer.getId())) throw new BusinessException("不能购买自己上架的商品");
        if (quantity > item.getQuantity()) throw new BusinessException("购买数量超过当前库存");
        if (payments.active(buyer.getId(), OrderKind.MARKETPLACE, inventoryId))
            throw new BusinessException("该商品已有待支付订单，请到我的订单继续支付或取消");
        return settleListing(item, seller, buyer, quantity, null);
    }

    @Override
    public Views.InventoryView settleListing(InventoryItem item, UserAccount seller, UserAccount buyer, int quantity, String paymentId) {
        InventoryOrder order = orders.marketplaceOrder(item, buyer.getId(), quantity);
        if (paymentId != null) {
            order.setPaymentId(paymentId);
            // 当前行只记录未预占数量。复用原有拆分过户逻辑时计入本次已锁定份额。
            item.setQuantity(item.getQuantity() + quantity);
        }
        String acquisitionId = item.getOrderId();
        var rewardType = item.isListingRewardGranted() ? null : item.getListingRewardType();
        orders.saveMarketplaceOrder(order, item);
        InventoryItem purchased = warehouse.receiveSale(item, order);
        var reward = rewards.grantFirstSale(seller, acquisitionId, rewardType, order);
        messages.sold(order, buyer.getNickname(), reward);
        return warehouse.inventoryView(purchased);
    }
}
