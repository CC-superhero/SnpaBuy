package com.snapbuy.service.impl;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.snapbuy.dto.Requests;
import com.snapbuy.dto.Views;
import com.snapbuy.entity.InventoryItem;
import com.snapbuy.entity.InventoryOrder;
import com.snapbuy.entity.Product;
import com.snapbuy.entity.PurchaseReceipt;
import com.snapbuy.entity.UserAccount;
import com.snapbuy.repository.InventoryOrderRepository;
import com.snapbuy.repository.PurchaseBatchRepository;
import com.snapbuy.repository.UserAccountRepository;
import com.snapbuy.service.CurrentUserService;
import com.snapbuy.service.OrderService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;

@Service
public class OrderServiceImpl implements OrderService {
    private final CurrentUserService current;
    private final UserAccountRepository users;
    private final InventoryOrderRepository orders;
    private final PurchaseBatchRepository writer;

    public OrderServiceImpl(CurrentUserService current, UserAccountRepository users,
                            InventoryOrderRepository orders, PurchaseBatchRepository writer) {
        this.current = current;
        this.users = users;
        this.orders = orders;
        this.writer = writer;
    }

    @Override
    public List<Views.OrderView> orders() {
        Long userId = current.currentId();
        List<InventoryOrder> rows = orders.findByBuyerIdOrderByCreatedAtDesc(userId);
        if (rows.isEmpty()) return List.of();
        Map<Long, UserAccount> accounts = accountsFor(rows);
        return rows.stream().map(order -> {
            UserAccount buyer = accounts.get(order.getBuyerId());
            UserAccount seller = order.getSellerId() == null ? null : accounts.get(order.getSellerId());
            return new Views.OrderView(order.getId(), order.getOrderType(), order.getBuyerId(),
                    nickname(buyer), phone(buyer),
                    order.getSellerId(), seller == null ? "—" : seller.getNickname(), phone(seller),
                    order.getProductName(), order.getImageUrl(), order.getQuantity(), order.getAmount(),
                    order.getPointsDiscount(), order.getCouponDiscount(), order.getSimulatedPaid(), order.getCreatedAt());
        }).toList();
    }

    @Override
    public List<Views.AdminOrderView> adminOrders(Requests.AdminOrderFilter filter) {
        current.requireAdmin();
        List<InventoryOrder> rows = orders.findAllByCreatedAtDesc();
        if (rows.isEmpty()) return List.of();
        Map<Long, UserAccount> accounts = accountsFor(rows);
        String orderId = filter == null ? "" : filter.orderId().toLowerCase(Locale.ROOT);
        String orderType = filter == null ? "" : filter.orderType();
        String productName = filter == null ? "" : filter.productName().toLowerCase(Locale.ROOT);
        String sellerNickname = filter == null ? "" : filter.sellerNickname().toLowerCase(Locale.ROOT);
        return rows.stream().map(order -> {
            UserAccount buyer = accounts.get(order.getBuyerId());
            UserAccount seller = accounts.get(order.getSellerId());
            String sellerName = order.getSellerId() == null ? "—" : nickname(seller);
            return new Views.AdminOrderView(order.getId(), order.getOrderType(),
                    order.getBuyerId(), nickname(buyer), phone(buyer),
                    order.getSellerId(), sellerName, phone(seller),
                    order.getProductName(), order.getImageUrl(), order.getQuantity(), order.getAmount(),
                    order.getPointsDiscount(), order.getCouponDiscount(), order.getSimulatedPaid(), order.getCreatedAt());
        })
                .filter(order -> orderId.isBlank() || order.id().toString().contains(orderId))
                .filter(order -> orderType.isBlank() || orderType.equals(order.orderType()))
                .filter(order -> productName.isBlank() || order.productName().toLowerCase(Locale.ROOT).contains(productName))
                .filter(order -> sellerNickname.isBlank() || order.sellerNickname().toLowerCase(Locale.ROOT).contains(sellerNickname))
                .toList();
    }

    private String nickname(UserAccount account) {
        return account == null ? "用户已注销" : account.getNickname();
    }

    private String phone(UserAccount account) {
        return account == null ? "—" : account.getPhone();
    }

    private Map<Long, UserAccount> accountsFor(List<InventoryOrder> rows) {
        List<Long> accountIds = rows.stream().flatMap(order -> Stream.of(order.getBuyerId(), order.getSellerId()))
                .filter(Objects::nonNull).distinct().toList();
        return users.selectByIds(accountIds).stream()
                .collect(Collectors.toMap(UserAccount::getId, account -> account));
    }

    @Override
    public Map<Long, InventoryOrder> originalPurchases(List<PurchaseReceipt> receipts) {
        if (receipts.isEmpty()) return Map.of();
        List<Long> ids = receipts.stream().map(PurchaseReceipt::getInventoryId).distinct().toList();
        return orders.findOriginalPurchases(ids).stream()
                .collect(Collectors.toMap(InventoryOrder::getInventoryId, order -> order));
    }

    @Override
    public InventoryOrder marketplaceOrder(InventoryItem item, Long buyerId, int quantity) {
        InventoryOrder order = new InventoryOrder();
        order.setId(IdWorker.getId());
        order.setOrderType("MARKETPLACE");
        order.setBuyerId(buyerId);
        order.setSellerId(item.getOwnerId());
        order.setProductId(item.getProductId());
        order.setProductName(item.getProductName());
        order.setImageUrl(item.getImageUrl());
        order.setQuantity(quantity);
        BigDecimal amount = item.getListingPrice().multiply(BigDecimal.valueOf(quantity));
        order.setAmount(amount);
        order.setSimulatedPaid(amount);
        order.setCreatedAt(LocalDateTime.now());
        return order;
    }

    @Override
    public void saveMarketplaceOrder(InventoryOrder order, Long inventoryId) {
        order.setInventoryId(inventoryId);
        orders.insert(order);
    }

    @Override
    public void assignOrderIds(List<PurchaseReceipt> sales) {
        for (PurchaseReceipt sale : sales) sale.setOrderId(IdWorker.getId());
    }

    @Override
    public void savePurchases(Product product, List<PurchaseReceipt> sales) {
        List<InventoryOrder> inventoryOrders = sales.stream().map(order -> {
            InventoryOrder record = new InventoryOrder();
            record.setId(order.getOrderId()); record.setOrderType("FLASH_SALE");
            record.setBuyerId(order.getBuyerId()); record.setInventoryId(order.getInventoryId());
            record.setProductId(order.getProductId()); record.setProductName(product.getName());
            record.setImageUrl(product.getImageUrl()); record.setQuantity(order.getQuantity());
            record.setAmount(product.getPrice().multiply(BigDecimal.valueOf(order.getQuantity())));
            record.setPointsDiscount(order.getPointsToUse().divide(BigDecimal.TEN));
            record.setCouponDiscount(order.getCouponDiscount());
            record.setSimulatedPaid(order.getPaidAmount()); record.setCreatedAt(order.getCreatedAt());
            return record;
        }).toList();
        writer.insertOrders(inventoryOrders);
    }
}
