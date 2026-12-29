package com.snapbuy.modules.order.service.impl;

import com.snapbuy.core.Codes.*;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.warehouse.entity.InventoryItem;
import com.snapbuy.modules.order.entity.InventoryOrder;
import com.snapbuy.modules.product.entity.Product;
import com.snapbuy.modules.order.entity.PurchaseReceipt;
import com.snapbuy.modules.system.entity.UserAccount;
import com.snapbuy.modules.order.mapper.InventoryOrderRepository;
import com.snapbuy.modules.operation.mapper.SpendingMapper;
import org.springframework.beans.factory.annotation.Value;
import com.snapbuy.modules.trade.mapper.PurchaseBatchRepository;
import com.snapbuy.modules.system.mapper.UserAccountRepository;
import com.snapbuy.modules.auth.service.CurrentUserService;
import com.snapbuy.modules.order.service.OrderService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snapbuy.common.BusinessException;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;

@Service
public class OrderServiceImpl implements OrderService {
    private final CurrentUserService current;
    private final UserAccountRepository users;
    private final SpendingMapper spending;
    @Value("${snapbuy.spending.write:false}") private boolean writeSpending;
    private final InventoryOrderRepository orders;
    private final PurchaseBatchRepository writer;

    private final com.snapbuy.core.logging.DiagnosticWriter diagnostics;

    public OrderServiceImpl(com.snapbuy.core.logging.DiagnosticWriter diagnostics, CurrentUserService current, UserAccountRepository users,
                            InventoryOrderRepository orders, SpendingMapper spending, PurchaseBatchRepository writer) {
        this.diagnostics = diagnostics;
        this.current = current;
        this.users = users;
        this.orders = orders;
        this.spending = spending;
        this.writer = writer;
    }

    private Page<InventoryOrder> page(Integer page, Integer size) {
        int number = page == null ? 1 : page;
        int limit = size == null ? 5 : size;
        if (number < 1 || !List.of(5, 10, 20, 50).contains(limit)) throw new BusinessException("订单分页参数无效");
        return new Page<>(number, limit);
    }

    private <T> Views.OrderPage<T> result(Page<InventoryOrder> page, List<T> items) {
        return new Views.OrderPage<>(items, page.getCurrent(), page.getSize(), page.getTotal(), page.getPages());
    }

    @Override
    public Views.OrderPage<Views.OrderView> orders(Requests.OrderFilter filter) {
        String userId = current.currentId();
        if (filter == null) filter = new Requests.OrderFilter(null, null, null, null, null);
        // 用户订单号走精确匹配，只复用后台查询中的类型和商品名称条件。
        var criteria = new Requests.AdminOrderFilter("", filter.orderType(), filter.productName(), "");
        var page = orders.search(page(filter.page(), filter.size()), userId, filter.orderId(), criteria);
        var rows = page.getRecords();
        if (rows.isEmpty()) return result(page, List.of());
        Map<String, UserAccount> accounts = accountsFor(rows);
        return result(page, rows.stream().map(order -> {
            UserAccount buyer = accounts.get(order.getBuyerId());
            UserAccount seller = order.getSellerId() == null ? null : accounts.get(order.getSellerId());
            return new Views.OrderView(order.getId(), order.getOrderType(), order.getBuyerId(),
                    nickname(buyer), phone(buyer),
                    order.getSellerId(), seller == null ? "—" : seller.getNickname(), phone(seller),
                    order.getProductName(), order.getImageUrl(), order.getQuantity(), order.getAmount(),
                    order.getPointsDiscount(), order.getCouponDiscount(), order.getSimulatedPaid(), order.getCreatedAt());
        }).toList());
    }

    @Override
    public Views.OrderPage<Views.AdminOrderView> adminOrders(Requests.AdminOrderFilter filter) {
        current.requireAdmin();
        if (filter == null) filter = new Requests.AdminOrderFilter("", null, "", "");
        var page = orders.search(page(filter.page(), filter.size()), null, null, filter);
        var rows = page.getRecords();
        if (rows.isEmpty()) return result(page, List.of());
        Map<String, UserAccount> accounts = accountsFor(rows);
        return result(page, rows.stream().map(order -> {
            UserAccount buyer = accounts.get(order.getBuyerId());
            UserAccount seller = accounts.get(order.getSellerId());
            String sellerName = order.getSellerId() == null ? "—" : nickname(seller);
            return new Views.AdminOrderView(order.getId(), order.getOrderType(),
                    order.getBuyerId(), nickname(buyer), com.snapbuy.core.secure.utils.SecureUtil.contact(phone(buyer)),
                    order.getSellerId(), sellerName, com.snapbuy.core.secure.utils.SecureUtil.contact(phone(seller)),
                    order.getProductName(), order.getImageUrl(), order.getQuantity(), order.getAmount(),
                    order.getPointsDiscount(), order.getCouponDiscount(), order.getSimulatedPaid(), order.getCreatedAt());
        }).toList());
    }

    private String nickname(UserAccount account) {
        return account == null ? "用户已注销" : account.getNickname();
    }

    private String phone(UserAccount account) {
        return account == null ? "—" : account.getPhone();
    }

    private Map<String, UserAccount> accountsFor(List<InventoryOrder> rows) {
        List<String> accountIds = rows.stream().flatMap(order -> Stream.of(order.getBuyerId(), order.getSellerId()))
                .filter(Objects::nonNull).distinct().toList();
        return users.selectByIds(accountIds).stream()
                .collect(Collectors.toMap(UserAccount::getId, account -> account));
    }

    @Override
    public Map<String, InventoryOrder> originalPurchases(List<PurchaseReceipt> receipts) {
        if (receipts.isEmpty()) return Map.of();
        List<String> ids = receipts.stream().map(PurchaseReceipt::getInventoryId).distinct().toList();
        return orders.findOriginalPurchases(ids).stream()
                .collect(Collectors.toMap(InventoryOrder::getInventoryId, order -> order));
    }

    @Override
    public InventoryOrder marketplaceOrder(InventoryItem item, String buyerId, int quantity) {
        InventoryOrder order = new InventoryOrder();
        order.setId(IdWorker.getIdStr());
        order.setOrderType(OrderKind.MARKETPLACE);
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
    public void saveMarketplaceOrder(InventoryOrder order, InventoryItem item) {
        if (order.getPaymentId() == null) {
            order.setTradeId(IdWorker.getIdStr());
            orders.insertMarketTrade(order, item);
        } else {
            order.setTradeId(orders.paymentTrade(order.getPaymentId()));
        }
        orders.insert(order);
        aggregate(List.of(order));
        diagnostics.transition(1, order.getId(), order.getBuyerId(), null, 1);
    }

    @Override
    public void assignOrderIds(List<PurchaseReceipt> sales) {
        for (PurchaseReceipt sale : sales) sale.setOrderId(IdWorker.getIdStr());
    }

    @Override
    public void savePurchases(Product product, List<PurchaseReceipt> sales) {
        List<InventoryOrder> inventoryOrders = sales.stream().map(order -> {
            InventoryOrder record = new InventoryOrder();
            record.setTradeId(order.getId());
            record.setPaymentId(order.getPaymentId());
            record.setId(order.getOrderId()); record.setOrderType(OrderKind.FLASH_SALE);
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
        aggregate(inventoryOrders);
        inventoryOrders.forEach(o -> diagnostics.transition(1, o.getId(), o.getBuyerId(), null, 1));
    }

    private void aggregate(List<InventoryOrder> inserted) {
        if (!writeSpending) return;
        Map<String, BigDecimal> amounts = new java.util.TreeMap<>();
        for (InventoryOrder order : inserted)
            amounts.merge(order.getBuyerId(), order.getSimulatedPaid(), BigDecimal::add);
        spending.add(amounts);
    }
}
