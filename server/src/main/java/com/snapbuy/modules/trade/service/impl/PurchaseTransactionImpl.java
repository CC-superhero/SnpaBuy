package com.snapbuy.modules.trade.service.impl;

import com.snapbuy.core.Codes.*;

import com.snapbuy.common.BusinessException;
import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.benefit.entity.Coupon;
import com.snapbuy.modules.order.entity.InventoryOrder;
import com.snapbuy.modules.benefit.entity.PointsLedger;
import com.snapbuy.modules.trade.entity.PaymentReservation;
import com.snapbuy.modules.product.entity.Product;
import com.snapbuy.modules.order.entity.PurchaseReceipt;
import com.snapbuy.modules.system.entity.UserAccount;
import com.snapbuy.modules.trade.mapper.PurchaseBatchRepository;
import com.snapbuy.modules.trade.mapper.PaymentRepository;
import com.snapbuy.modules.trade.mapper.PurchaseBatchRepository.Key;
import com.snapbuy.modules.system.mapper.UserAccountRepository;
import com.snapbuy.modules.operation.service.ConfigService;
import com.snapbuy.modules.benefit.service.CouponService;
import com.snapbuy.modules.auth.service.CurrentUserService;
import com.snapbuy.modules.notice.service.NoticeService;
import com.snapbuy.modules.order.service.OrderService;
import com.snapbuy.modules.benefit.service.PointsService;
import com.snapbuy.modules.product.service.ProductService;
import com.snapbuy.modules.trade.service.PurchaseService.Order;
import com.snapbuy.modules.trade.service.PurchaseService.Result;
import com.snapbuy.modules.trade.service.PurchaseTransaction;
import com.snapbuy.modules.warehouse.service.WarehouseService;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PurchaseTransactionImpl implements PurchaseTransaction {
    private final CurrentUserService current;
    private final ProductService products;
    private final UserAccountRepository users;
    private final CouponService coupons;
    private final PointsService points;
    private final OrderService orderService;
    private final WarehouseService warehouse;
    private final NoticeService notices;
    private final ConfigService config;
    private final PurchaseBatchRepository writer;
    private final PaymentRepository payments;

    public PurchaseTransactionImpl(ProductService products, UserAccountRepository users, CouponService coupons,
                                   PointsService points, OrderService orderService, WarehouseService warehouse,
                                   NoticeService notices, ConfigService config, PurchaseBatchRepository writer,
                                   CurrentUserService current, PaymentRepository payments) {
        this.payments = payments;
        this.current = current;
        this.products = products;
        this.users = users;
        this.coupons = coupons;
        this.points = points;
        this.orderService = orderService;
        this.warehouse = warehouse;
        this.notices = notices;
        this.config = config;
        this.writer = writer;
    }

    // 等待其他商品的买家锁后，必须能读到刚提交的券状态与抢购回执。
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public List<Result> purchase(String productId, List<Order> orders) {
        Product product = products.lockForSale(productId);
        List<String> buyers = orders.stream().map(Order::buyerId).distinct().toList();
        List<String> ids = Stream.concat(buyers.stream(), users.inviterIds(buyers).stream()).distinct().sorted().toList();
        Map<String, UserAccount> accounts = writer.lockAccounts(ids);
        List<Key> keys = orders.stream().map(o -> new Key(o.buyerId(), o.request().requestId())).distinct().toList();
        Map<Key, PurchaseReceipt> seen = new HashMap<>();
        List<PurchaseReceipt> previous = writer.receipts(keys);
        // 旧版一键成交接口不能绕过新流程中已有的待支付单或重复使用其编号。
        var pendingBuyers = new HashSet<String>();
        var reservedKeys = new HashSet<Key>();
        for (var row : payments.flashConflicts(productId, buyers, keys)) {
            if (!row.market() && productId.equals(row.targetId) && PayState.PENDING.equals(row.status))
                pendingBuyers.add(row.buyerId);
            reservedKeys.add(new Key(row.buyerId, row.requestId));
        }
        for (var r : previous) {
            seen.put(new Key(r.getBuyerId(), r.getRequestId()), r);
        }
        Map<String, InventoryOrder> originals = orderService.originalPurchases(previous);
        List<String> couponIds = orders.stream().map(o -> o.request().couponId()).filter(Objects::nonNull).distinct().toList();
        Map<String, Coupon> vouchers = coupons.loadBatch(couponIds);
        var rates = config.settings();
        List<PurchaseReceipt> sales = new ArrayList<>();
        List<PointsLedger> entries = new ArrayList<>();
        List<Supplier<Result>> replies = new ArrayList<>();
        for (Order order : orders) {
            try {
                UserAccount buyer = current.requireActive(accounts.get(order.buyerId()));
                Requests.Purchase request = order.request();
                Key key = new Key(buyer.getId(), request.requestId());
                PurchaseReceipt existing = seen.get(key);
                if (existing != null) {
                    // 同批首次成交尚未回填库存 ID，跨批重试则必须使用已提交的原单。
                    InventoryOrder original = existing.getInventoryId() == null ? null : originals.get(existing.getInventoryId());
                    if (existing.getInventoryId() != null && original == null)
                        throw new BusinessException("未找到原抢购订单，请核对订单记录");
                    validateRetry(existing, productId, request, original == null ? existing.getQuantity() : original.getQuantity());
                    if (original != null) {
                        var view = receiptView(existing, original, buyer.getPoints());
                        replies.add(() -> new Result(view, null));
                    } else {
                        replies.add(reply(existing, product, buyer.getPoints(), "本次抢购已完成"));
                    }
                    continue;
                }
                if (pendingBuyers.contains(buyer.getId()) || reservedKeys.contains(key))
                    throw new BusinessException("已有支付记录，请查看我的订单");
                PurchaseReceipt sale = confirm(product, buyer, accounts.get(buyer.getInviterId()), request,
                        request.couponId() == null ? null : vouchers.get(request.couponId()), rates.purchasePointsPerYuan(), rates.invitePointsPerYuan(), entries);
                seen.put(key, sale);
                sales.add(sale);
                replies.add(reply(sale, product, buyer.getPoints(), "模拟确认完成，商品已存入已购买仓库"));
            } catch (BusinessException rejected) {
                // 所有业务校验均在变更前完成，其他买家仍可正常抢购。
                replies.add(() -> new Result(null, rejected));
            }
        }
        if (!sales.isEmpty()) {
            products.saveStock(product);
            orderService.assignOrderIds(sales);
            writer.insertReceipts(product, sales);
            orderService.savePurchases(product, sales);
            warehouse.receivePurchases(product, sales);
            notices.purchased(product, sales);
            points.saveBatch(entries);
            coupons.redeemBatch(sales.stream().map(PurchaseReceipt::getCouponId).filter(Objects::nonNull).toList());
        }
        return replies.stream().map(Supplier::get).toList();
    }

    private Supplier<Result> reply(PurchaseReceipt sale, Product product, BigDecimal balance, String message) {
        return () -> new Result(new Views.PurchaseView(sale.getInventoryId(), product.getId(), product.getName(),
                product.getImageUrl(), product.getPrice().multiply(BigDecimal.valueOf(sale.getQuantity())),
                product.getPrice().multiply(BigDecimal.valueOf(sale.getQuantity())).subtract(sale.getPaidAmount()),
                sale.getPaidAmount(), balance, message, sale.getQuantity()), null);
    }

    private PurchaseReceipt confirm(Product product, UserAccount buyer, UserAccount inviter, Requests.Purchase request,
                                    Coupon coupon, BigDecimal rewardRate, BigDecimal inviteRate, List<PointsLedger> entries) {
        PurchaseReceipt receipt = quote(product, buyer, request, coupon);
        products.deduct(product, receipt.getQuantity());
        if (coupon != null) coupon.setUsed(true);
        points.applyPurchase(buyer, inviter, product, receipt.getPointsToUse(), receipt.getPaidAmount(), rewardRate, inviteRate, entries);
        return receipt;
    }

    @Override
    public PurchaseReceipt quote(Product product, UserAccount buyer, Requests.Purchase request, Coupon coupon) {
        int quantity = products.checkPurchase(product, request);
        String buyerId = buyer.getId();
        BigDecimal pointsToUse = request.pointsToUse() == null ? BigDecimal.ZERO : request.pointsToUse();
        BigDecimal pointsDiscount = points.discount(buyer, pointsToUse);
        BigDecimal totalPrice = product.getPrice().multiply(BigDecimal.valueOf(quantity));
        BigDecimal couponDiscount = request.couponId() == null ? BigDecimal.ZERO
                : coupons.discount(coupon, buyerId, totalPrice, pointsDiscount);
        if (pointsDiscount.add(couponDiscount).compareTo(totalPrice) > 0)
            throw new BusinessException("积分和优惠券折抵不能超过商品金额");
        BigDecimal simulatedPayable = totalPrice.subtract(pointsDiscount).subtract(couponDiscount).max(BigDecimal.ZERO);

        PurchaseReceipt receipt = new PurchaseReceipt();
        receipt.setBuyerId(buyerId); receipt.setProductId(product.getId());
        receipt.setRequestId(request.requestId());
        receipt.setQuantity(quantity);
        receipt.setPointsToUse(pointsToUse); receipt.setCouponId(request.couponId());
        receipt.setCouponDiscount(couponDiscount);
        receipt.setPaidAmount(simulatedPayable);
        return receipt;
    }

    @Override
    public void settleReserved(Product product, UserAccount buyer, UserAccount inviter, PaymentReservation hold) {
        // 库存、积分和优惠券均已在下单时预扣。成交订单独立发号。
        List<PointsLedger> entries = new ArrayList<>();
        var rates = config.settings();
        points.applyPurchase(buyer, inviter, product, BigDecimal.ZERO, hold.payable,
                rates.purchasePointsPerYuan(), rates.invitePointsPerYuan(), entries);
        PurchaseReceipt sale = new PurchaseReceipt();
        sale.setBuyerId(buyer.getId());
        sale.setPaymentId(hold.id);
        sale.setId(hold.tradeId);
        orderService.assignOrderIds(List.of(sale));
        sale.setRequestId(hold.requestId);
        sale.setProductId(product.getId());
        sale.setQuantity(hold.quantity);
        sale.setPointsToUse(hold.pointsHeld);
        sale.setCouponId(hold.couponId);
        sale.setCouponDiscount(hold.couponDiscount);
        sale.setPaidAmount(hold.payable);
        var sales = List.of(sale);
        orderService.savePurchases(product, sales);
        warehouse.receivePurchases(product, sales);
        notices.purchased(product, sales);
        points.saveBatch(entries);
    }

    private Views.PurchaseView receiptView(PurchaseReceipt receipt, InventoryOrder original, BigDecimal balance) {
        BigDecimal discount = original.getAmount().subtract(receipt.getPaidAmount());
        return new Views.PurchaseView(receipt.getInventoryId(), receipt.getProductId(), original.getProductName(), original.getImageUrl(),
                original.getAmount(), discount, receipt.getPaidAmount(), balance, "本次抢购已完成", original.getQuantity());
    }

    private void validateRetry(PurchaseReceipt receipt, String productId, Requests.Purchase request, int originalQuantity) {
        BigDecimal requestedPoints = request.pointsToUse() == null ? BigDecimal.ZERO : request.pointsToUse();
        if (!receipt.getProductId().equals(productId) || receipt.getPointsToUse().compareTo(requestedPoints) != 0
                || !java.util.Objects.equals(receipt.getCouponId(), request.couponId()))
            throw new BusinessException("本次抢购编号已用于不同的商品或抵扣选项");
        int requestedQuantity = request.quantity() == null ? 1 : request.quantity();
        if (originalQuantity != requestedQuantity)
            throw new BusinessException("本次抢购编号已用于不同的购买数量");
    }
}
