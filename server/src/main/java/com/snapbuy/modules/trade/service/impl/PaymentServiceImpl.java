package com.snapbuy.modules.trade.service.impl;

import com.snapbuy.modules.auth.service.CurrentUserService;
import com.snapbuy.modules.benefit.mapper.CouponRepository;
import com.snapbuy.modules.benefit.service.PointsService;
import com.snapbuy.modules.order.mapper.PurchaseReceiptRepository;
import com.snapbuy.modules.product.entity.Product;
import com.snapbuy.modules.product.mapper.ProductRepository;
import com.snapbuy.modules.system.entity.UserAccount;
import com.snapbuy.modules.system.mapper.UserAccountRepository;
import com.snapbuy.modules.trade.entity.PaymentReservation;
import com.snapbuy.modules.trade.mapper.PaymentRepository;
import com.snapbuy.modules.trade.service.MarketService;
import com.snapbuy.modules.trade.service.PaymentService;
import com.snapbuy.modules.trade.service.PurchaseTransaction;
import com.snapbuy.modules.trade.service.StockGate;
import com.snapbuy.modules.warehouse.entity.InventoryItem;
import com.snapbuy.modules.warehouse.mapper.InventoryRepository;
import com.snapbuy.modules.warehouse.service.WarehouseService;

import com.snapbuy.core.Codes.*;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.snapbuy.common.BusinessException;
import com.snapbuy.common.dto.Requests;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class PaymentServiceImpl implements PaymentService {
    private static final Logger log = LoggerFactory.getLogger(PaymentServiceImpl.class);
    private final PaymentRepository payments;
    private final PurchaseReceiptRepository receipts;
    private final UserAccountRepository users;
    private final ProductRepository products;
    private final InventoryRepository inventory;
    private final CouponRepository coupons;
    private final CurrentUserService current;
    private final PurchaseTransaction flash;
    private final WarehouseService warehouse;
    private final MarketService market;
    private final PointsService points;
    private final StockGate gate;
    private final TransactionTemplate tx;

    private final com.snapbuy.core.logging.DiagnosticWriter diagnostics;

    public PaymentServiceImpl(com.snapbuy.core.logging.DiagnosticWriter diagnostics, PaymentRepository payments, UserAccountRepository users, ProductRepository products,
                              InventoryRepository inventory, CouponRepository coupons, CurrentUserService current,
                              PurchaseTransaction flash, WarehouseService warehouse, MarketService market,
                              PointsService points, StockGate gate, PlatformTransactionManager manager,
                              PurchaseReceiptRepository receipts) {
        this.diagnostics = diagnostics;
        this.receipts = receipts;
        this.payments = payments;
        this.users = users;
        this.products = products;
        this.inventory = inventory;
        this.coupons = coupons;
        this.current = current;
        this.flash = flash;
        this.warehouse = warehouse;
        this.market = market;
        this.points = points;
        this.gate = gate;
        this.tx = new TransactionTemplate(manager);
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    private static LocalDateTime now() {
        return LocalDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
    }

    private Payment view(PaymentReservation row, BigDecimal balance) {
        return new Payment(row.id, row.orderType, row.targetId, row.productName, row.imageUrl, row.sellerName,
                row.quantity, row.amount, row.pointsHeld.divide(BigDecimal.TEN, 2, RoundingMode.HALF_UP),
                row.couponDiscount, row.payable, row.status, row.expiresAt.toInstant(ZoneOffset.UTC).toEpochMilli(),
                System.currentTimeMillis(), balance, PayState.PAID.equals(row.status) ? payments.paidOrderId(row.id) : null);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(readOnly = true)
    public Payment status(Lookup request) {
        if ((request.id() == null) == (request.requestId() == null)
                || (request.requestId() != null && request.requestId().isBlank()))
            throw new BusinessException("请提供支付号或原请求号中的一项");
        var user = current.current();
        var row = request.id() == null ? payments.byRequest(user.getId(), request.requestId())
                : payments.details(request.id());
        if (row == null || !user.getId().equals(row.buyerId)) throw new BusinessException("订单不存在");
        return view(row, user.getPoints());
    }

    @Override
    public List<Payment> pending() {
        UserAccount buyer = current.current();
        return payments.pending(buyer.getId()).stream().map(p -> view(p, buyer.getPoints())).toList();
    }

    private record Reservation(Payment payment, boolean created) {}

    @Override
    public Payment reserve(Reserve request) {
        if (request.orderType() != OrderKind.FLASH_SALE && request.orderType() != OrderKind.MARKETPLACE)
            throw new BusinessException("订单类型无效");
        String buyer = current.currentId();
        String target = request.targetId();
        boolean listing = OrderKind.MARKETPLACE.equals(request.orderType());
        var admission = gate.tryReserve(request.orderType(), target, request.quantity().intValueExact(), () -> listing
                ? inventory.findById(target).map(InventoryItem::getQuantity).orElse(0)
                : products.findById(target).map(Product::getRemainingQuantity).orElse(0));
        if (admission == StockGate.Admission.UNAVAILABLE && payments.byRequest(buyer, request.requestId()) == null)
            throw new BusinessException("商品库存不足");
        Reservation result = null;
        try {
            result = tx.execute(status -> create(buyer, request, listing));
            return result.payment();
        } finally {
            // 回滚或幂等重试不能盲目加回 Redis，直接丢弃快照，下次从数据库重建。
            if (admission == StockGate.Admission.DEBITED && (result == null || !result.created()))
                gate.invalidate(request.orderType(), target);
        }
    }

    private UserAccount lockUser(String id) {
        return users.lockById(id).orElseThrow(() -> new BusinessException("用户不存在"));
    }

    private Reservation create(String buyerId, Reserve r, boolean listing) {
        PaymentReservation row = new PaymentReservation();
        row.tradeId = IdWorker.getIdStr();
        row.id = IdWorker.getIdStr();
        row.buyerId = buyerId;
        row.requestId = r.requestId();
        row.orderType = r.orderType();
        row.targetId = r.targetId();
        row.expectedUpdatedAt = listing ? r.expectedUpdatedAt() : null;
        row.quantity = r.quantity().intValueExact();
        // 平台按商品、账户顺序加锁；闲置按账户 ID 升序、挂单顺序加锁。
        Product product = listing ? null : products.lockById(row.targetId).orElse(null);
        String sellerId = listing ? inventory.findById(row.targetId).map(InventoryItem::getOwnerId).orElse(null) : null;
        UserAccount seller = sellerId != null && sellerId.compareTo(buyerId) < 0 ? lockUser(sellerId) : null;
        UserAccount buyer = current.requireActive(lockUser(buyerId));
        PaymentReservation previous = payments.byRequest(buyerId, row.requestId);
        BigDecimal use = r.pointsToUse() == null ? BigDecimal.ZERO : r.pointsToUse();
        if (previous != null) {
            if (!previous.orderType.equals(row.orderType) || !previous.targetId.equals(row.targetId)
                    || !Objects.equals(previous.expectedUpdatedAt, row.expectedUpdatedAt)
                    || previous.quantity != row.quantity || !Objects.equals(previous.couponId, r.couponId())
                    || previous.pointsHeld.compareTo(use) != 0
                    || previous.amount.compareTo(r.expectedPrice().multiply(BigDecimal.valueOf(row.quantity))) != 0)
                throw new BusinessException("下单编号已用于其他商品或不同的购买选项");
            return new Reservation(view(previous, buyer.getPoints()), false);
        }
        if (receipts.findByBuyerIdAndRequestId(buyerId, row.requestId).isPresent())
            throw new BusinessException("该编号已有成交记录，请查看我的订单");
        if (payments.active(buyerId, row.orderType, row.targetId))
            throw new BusinessException("该商品已有待支付订单，请到我的订单继续支付或取消");
        if (listing) {
            if (sellerId == null || sellerId.equals(buyerId)) throw new BusinessException("商品不存在或不能购买自己的商品");
            if (seller == null) seller = lockUser(sellerId);
            if (seller.isBanned() || seller.isDeleted()) throw new BusinessException("卖家当前不可交易");
            if (use.signum() != 0 || r.couponId() != null) throw new BusinessException("闲置交易不支持积分或优惠券");
            InventoryItem item = warehouse.lockListing(row.targetId);
            if (!sellerId.equals(item.getOwnerId()) || !StockState.LISTED.equals(item.getStatus()) || !item.isOnline()
                    || !item.getUpdatedAt().equals(r.expectedUpdatedAt()) || item.getListingPrice().compareTo(r.expectedPrice()) != 0)
                throw new BusinessException("商品信息已变化，请刷新后重新确认");
            if (item.getQuantity() < row.quantity) throw new BusinessException("购买数量超过当前库存");
            row.sellerId = sellerId;
            row.productVersionId = item.getProductVersionId();
            row.unitPrice = item.getListingPrice();
            row.sellerName = seller.getNickname();
            row.productName = item.getProductName();
            row.imageUrl = item.getImageUrl();
            row.amount = item.getListingPrice().multiply(BigDecimal.valueOf(row.quantity));
            row.payable = row.amount;
            item.setQuantity(item.getQuantity() - row.quantity);
            inventory.save(item);
        } else {
            var input = new Requests.Purchase(row.requestId, use, r.couponId(), r.expectedPrice(), row.quantity);
            var quote = flash.quote(product, buyer, input, r.couponId() == null ? null : coupons.selectById(r.couponId()));
            row.sellerName = "平台";
            row.productName = product.getName();
            row.productVersionId = product.getCurrentVersionId();
            row.unitPrice = product.getPrice();
            row.imageUrl = product.getImageUrl();
            row.amount = product.getPrice().multiply(BigDecimal.valueOf(row.quantity));
            row.pointsHeld = use;
            row.couponId = r.couponId();
            row.couponDiscount = quote.getCouponDiscount();
            row.payable = quote.getPaidAmount();
            product.setRemainingQuantity(product.getRemainingQuantity() - row.quantity);
            products.updateById(product);
            points.holdPoints(buyer, use, false);
            if (row.couponId != null && coupons.redeem(List.of(row.couponId)) != 1)
                throw new BusinessException("优惠券不可用");
        }
        row.createdAt = now();
        row.expiresAt = row.createdAt.plusMinutes(5);
        payments.reserveTrade(row);
        payments.insert(row);
        diagnostics.transition(2, row.id, buyerId, null, 1);
        return new Reservation(view(row, buyer.getPoints()), true);
    }

    @Override
    public Payment pay(String id) { return finish(id, current.currentId(), PayState.PAID); }

    @Override
    public Payment cancel(String id) { return finish(id, current.currentId(), PayState.CANCELLED); }

    @Override
    @Scheduled(fixedDelay = 1000)
    public void expireDue() {
        for (String id : payments.expired(now())) {
            try { finish(id, null, PayState.EXPIRED); }
            catch (RuntimeException ex) { log.error("待支付单 {} 超时释放失败，下轮重试", id, ex); }
        }
    }

    private Payment finish(String id, String actor, PayState action) {
        Payment result = tx.execute(status -> {
            PaymentReservation row = payments.lock(id);
            if (row == null || (actor != null && !row.buyerId.equals(actor)))
                throw new BusinessException("订单不存在");
            if (!PayState.PENDING.equals(row.status))
                return actor == null ? null : view(row, current.current().getPoints());

            Product product = row.market() ? null : products.lockById(row.targetId)
                    .orElseThrow(() -> new BusinessException("预占商品不存在"));
            String otherId = row.sellerId;
            if (!row.market() && PayState.PAID.equals(action))
                otherId = users.findById(row.buyerId).orElseThrow().getInviterId();
            UserAccount other = otherId != null && otherId.compareTo(row.buyerId) < 0 ? lockUser(otherId) : null;
            UserAccount buyer = lockUser(row.buyerId);
            if (otherId != null && other == null) other = lockUser(otherId);
            InventoryItem item = row.market() ? warehouse.lockListing(row.targetId) : null;
            if (item != null && (!row.sellerId.equals(item.getOwnerId()) || !StockState.LISTED.equals(item.getStatus())))
                throw new BusinessException("预占库存不匹配");

            // 等待库存锁期间也可能过期。先在同一事务中关闭占位，再判断挂单是否还有其他买家。
            LocalDateTime instant = now();
            if (!instant.isBefore(row.expiresAt)) row.status = PayState.EXPIRED;
            else if (PayState.EXPIRED.equals(action)) return null;
            else row.status = action;
            if (payments.finish(row.id, row.status, actor, instant) != 1 || payments.releaseSlot(row.tradeId, actor) != 1) throw new BusinessException("订单状态已变化");
            diagnostics.transition(2, row.id, actor, 1, switch (row.status) {
                case PAID -> 2;
                case CANCELLED -> 3;
                default -> 4;
            });
            if (PayState.PAID.equals(row.status)) {
                current.requireActive(buyer);
                if (row.market()) {
                    if (other.isBanned() || other.isDeleted()) throw new BusinessException("卖家当前不可交易，请取消订单");
                    market.settleListing(item, other, buyer, row.quantity, row.id);
                } else {
                    flash.settleReserved(product, buyer, other, row);
                }
            } else if (row.market()) {
                warehouse.releaseListing(item, row.quantity);
            } else {
                product.setRemainingQuantity(product.getRemainingQuantity() + row.quantity);
                products.updateById(product);
                points.holdPoints(buyer, row.pointsHeld, true);
                if (row.couponId != null && coupons.release(row.couponId, row.buyerId) != 1)
                    throw new BusinessException("预占优惠券状态异常");
            }
            return view(row, buyer.getPoints());
        });
        if (result != null && !PayState.PAID.equals(result.status())) gate.invalidate(result.orderType(), result.targetId());
        return result;
    }
}
