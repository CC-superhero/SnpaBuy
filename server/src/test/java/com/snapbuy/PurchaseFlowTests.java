package com.snapbuy;

import com.snapbuy.core.Codes.*;

import com.snapbuy.common.BusinessException;
import com.snapbuy.modules.auth.dto.AuthDtos;
import com.snapbuy.common.dto.Requests;
import com.snapbuy.modules.benefit.entity.Coupon;
import com.snapbuy.modules.product.entity.Product;
import com.snapbuy.modules.system.entity.UserAccount;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.snapbuy.modules.order.entity.InventoryOrder;
import com.snapbuy.modules.order.mapper.InventoryOrderRepository;
import com.snapbuy.modules.benefit.mapper.CouponRepository;
import com.snapbuy.modules.warehouse.mapper.InventoryRepository;
import com.snapbuy.modules.product.mapper.ProductRepository;
import com.snapbuy.modules.trade.mapper.PaymentRepository;
import com.snapbuy.modules.trade.service.PaymentService;
import com.snapbuy.modules.system.mapper.UserAccountRepository;
import com.snapbuy.modules.order.service.OrderService;
import com.snapbuy.modules.operation.service.OperationLogService;
import com.snapbuy.modules.notice.service.NoticeService;
import com.snapbuy.modules.warehouse.service.WarehouseService;
import com.snapbuy.modules.operation.service.ConfigService;
import com.snapbuy.modules.operation.service.DashboardService;
import com.snapbuy.modules.system.service.ProfileService;
import com.snapbuy.modules.benefit.service.PointsService;
import com.snapbuy.modules.benefit.service.CouponService;
import com.snapbuy.modules.trade.service.MarketService;
import com.snapbuy.modules.auth.service.AuthService;
import com.snapbuy.modules.trade.service.PurchaseService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.TestPropertySource;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@TestPropertySource(properties = {
        "snapbuy.spending.write=true", "snapbuy.spending.read=true",
        "spring.datasource.url=jdbc:h2:mem:snapbuypurchasetest;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "snapbuy.data-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "snapbuy.admin.phone=13800000000",
        "snapbuy.admin.password=SnapBuy@123"
})
class PurchaseFlowTests {
    @Autowired PaymentService payments;
    @Autowired PaymentRepository reservations;

    private PaymentService.Reserve reserveFlash(Product p, String key) {
        return new PaymentService.Reserve(key, OrderKind.FLASH_SALE, p.getId(), BigDecimal.ONE, p.getPrice(), null, null, null);
    }

    @Test
    void reservationHoldsBenefitsAndCancellationOrExpiryRestoresExactlyOnce() {
        var buyer = register("13941001101", "SNAPADMIN");
        authenticate(buyer.getInviterId());
        pointsService.grantPoints(buyer.getId(), new Requests.Grant(BigDecimal.TEN, null));
        String coupon = couponService.grantCoupon(buyer.getId(), new Requests.CouponGrant(BigDecimal.TEN)).id();
        Product p = product("预占优惠", 1500, 1);
        authenticate(buyer.getId());
        var request = new PaymentService.Reserve("hold", OrderKind.FLASH_SALE, p.getId(), BigDecimal.ONE,
                p.getPrice(), null, BigDecimal.TEN, coupon);
        var hold = payments.reserve(request);
        assertThat(hold.status()).isEqualTo(PayState.PENDING);
        assertThat(hold.expiresAt() - hold.serverTime()).isBetween(295000L, 300000L);
        assertThat(hold.payable()).isEqualByComparingTo("1489");
        assertThat(hold.pointsBalance()).isZero();
        assertThat(coupons.selectById(coupon).isUsed()).isTrue();
        assertThat(payments.reserve(request).id()).isEqualTo(hold.id());
        assertThatThrownBy(() -> payments.reserve(reserveFlash(p, "duplicate"))).isInstanceOf(BusinessException.class);
        assertThat(products.selectById(p.getId()).getRemainingQuantity()).isZero();
        assertThat(orderService.orders(null).items()).isEmpty();
        assertThat(warehouseService.warehouse()).isEmpty();
        authenticate(buyer.getInviterId());
        assertThatThrownBy(() -> payments.cancel(hold.id())).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> payments.pay(hold.id())).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> catalog.deleteProduct(p.getId())).isInstanceOf(BusinessException.class);
        authenticate(buyer.getId());
        assertThat(payments.cancel(hold.id()).pointsBalance()).isEqualByComparingTo("10");
        assertThat(payments.cancel(hold.id()).status()).isEqualTo(PayState.CANCELLED);
        assertThat(payments.pay(hold.id()).status()).isEqualTo(PayState.CANCELLED);
        assertThat(payments.reserve(request).status()).isEqualTo(PayState.CANCELLED);
        assertThat(coupons.selectById(coupon).isUsed()).isFalse();
        var next = payments.reserve(new PaymentService.Reserve("expire", OrderKind.FLASH_SALE, p.getId(),
                BigDecimal.ONE, p.getPrice(), null, BigDecimal.TEN, coupon));
        var row = reservations.selectById(next.id());
        row.expiresAt = row.expiresAt.minusMinutes(6);
        reservations.updateById(row);
        assertThat(payments.pay(next.id()).status()).isEqualTo(PayState.EXPIRED);
        payments.expireDue();
        assertThat(users.selectById(buyer.getId()).getPoints()).isEqualByComparingTo("10");
        assertThat(coupons.selectById(coupon).isUsed()).isFalse();
        assertThat(products.selectById(p.getId()).getRemainingQuantity()).isOne();
        var last = payments.reserve(new PaymentService.Reserve("pay", OrderKind.FLASH_SALE, p.getId(),
                BigDecimal.ONE, p.getPrice(), null, BigDecimal.TEN, coupon));
        assertThat(payments.pay(last.id()).pointsBalance()).isEqualByComparingTo("14890");
        assertThat(payments.pay(last.id()).status()).isEqualTo(PayState.PAID);
        assertThat(payments.cancel(last.id()).status()).isEqualTo(PayState.PAID);
        assertThat(orderService.orders(null).items()).singleElement().satisfies(order -> {
            assertThat(order.id()).isNotEqualTo(last.id());
            assertThat(payments.status(new PaymentService.Lookup(last.id(), null)).orderId()).isEqualTo(order.id());
            assertThat(payments.status(new PaymentService.Lookup(null, "pay")).orderId()).isEqualTo(order.id());
            assertThat(order.simulatedPaid()).isEqualByComparingTo("1489");
        });
        assertThat(warehouseService.warehouse()).hasSize(1);
        assertThat(noticeService.notices()).hasSize(1);
        assertThat(products.selectById(p.getId()).getRemainingQuantity()).isZero();
    }

    @Test
    void legacyAndReservedCheckoutCannotDoubleDeliverOrReuseClosedIds() {
        var buyer = register("13941001107", "SNAPADMIN");
        authenticate(buyer.getId());
        Product p = product("兼容购买", 45, 5);
        var hold = payments.reserve(reserveFlash(p, "shared"));
        assertThatThrownBy(() -> purchaseService.purchase(p.getId(), new Requests.Purchase("direct", null, null)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> payments.reserve(reserveFlash(p, "different"))).isInstanceOf(BusinessException.class);
        payments.pay(hold.id());
        var retry = purchaseService.purchase(p.getId(), new Requests.Purchase("shared", null, null));
        assertThat(retry.quantity()).isOne();
        assertThat(orderService.orders(null).items()).hasSize(1);
        assertThat(products.selectById(p.getId()).getRemainingQuantity()).isEqualTo(4);
        payments.cancel(payments.reserve(reserveFlash(p, "closed")).id());
        assertThatThrownBy(() -> purchaseService.purchase(p.getId(), new Requests.Purchase("closed", null, null)))
                .isInstanceOf(BusinessException.class);
        purchaseService.purchase(p.getId(), new Requests.Purchase("direct", null, null));
        assertThatThrownBy(() -> payments.reserve(reserveFlash(p, "direct"))).isInstanceOf(BusinessException.class);
        assertThat(products.selectById(p.getId()).getRemainingQuantity()).isEqualTo(3);
    }

    @Test
    void fullyHeldListingStaysVisibleUntilFinalCancellation() {
        var seller = register("13941001881", "SNAPADMIN");
        var buyer = register("13941001882", "SNAPADMIN");
        authenticate(seller.getId());
        Product p = product("最后一件", 80, 1);
        String batch = purchaseService.purchase(p.getId(), new Requests.Purchase("last", null, null, null, 1)).inventoryId();
        String target = warehouseService.listInventory(batch, new Requests.Listing(BigDecimal.TEN, RewardKind.POINTS, 1)).id();
        authenticate(buyer.getId());
        var hold = payments.reserve(new PaymentService.Reserve("held", OrderKind.MARKETPLACE, target,
                BigDecimal.ONE, BigDecimal.TEN, marketService.marketItem(target).updatedAt(), null, null));
        authenticate(seller.getId());
        assertThat(warehouseService.warehouse()).singleElement().satisfies(item -> {
            assertThat(item.id()).isEqualTo(target);
            assertThat(item.online()).isTrue();
            assertThat(item.quantity()).isZero();
        });
        warehouseService.unlistInventory(target);
        assertThatThrownBy(() -> warehouseService.unlistInventory(target)).isInstanceOf(BusinessException.class);
        authenticate(seller.getInviterId());
        assertThat(warehouseService.userInventory(seller.getId())).singleElement().satisfies(item -> {
            assertThat(item.status()).isEqualTo(StockState.LISTED);
            assertThat(item.online()).isFalse();
        });
        authenticate(buyer.getId());
        payments.cancel(hold.id());
        payments.cancel(hold.id());
        authenticate(seller.getId());
        assertThat(warehouseService.warehouse()).singleElement().satisfies(item -> {
            assertThat(item.id()).isEqualTo(batch);
            assertThat(item.quantity()).isOne();
        });
    }

    @Test
    void marketHoldsSurviveUnlistingAndReleaseToSourceBatch() {
        var seller = register("13941001102", "SNAPADMIN");
        var a = register("13941001103", "SNAPADMIN");
        var b = register("13941001104", "SNAPADMIN");
        authenticate(seller.getId());
        Product p = product("耳机", 80, 10);
        String batch = purchaseService.purchase(p.getId(), new Requests.Purchase("eight", null, null, null, 8)).inventoryId();
        String other = purchaseService.purchase(p.getId(), new Requests.Purchase("two", null, null, null, 2)).inventoryId();
        String target = warehouseService.listInventory(batch, new Requests.Listing(BigDecimal.TEN, RewardKind.POINTS, 4)).id();
        authenticate(a.getId());
        var first = payments.reserve(new PaymentService.Reserve("one", OrderKind.MARKETPLACE, target,
                BigDecimal.ONE, BigDecimal.TEN, marketService.marketItem(target).updatedAt(), null, null));
        authenticate(b.getId());
        var second = payments.reserve(new PaymentService.Reserve("two", OrderKind.MARKETPLACE, target,
                BigDecimal.valueOf(2), BigDecimal.TEN, marketService.marketItem(target).updatedAt(), null, null));
        assertThat(marketService.marketItem(target).quantity()).isOne();
        assertThatThrownBy(() -> marketService.buyListing(target, marketService.marketItem(target).updatedAt(), BigDecimal.ONE))
                .isInstanceOf(BusinessException.class);
        authenticate(seller.getInviterId());
        assertThatThrownBy(() -> warehouseService.removeInventory(target)).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> warehouseService.transfer(target, new Requests.Transfer(b.getId(), 1, null))).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> warehouseService.adjust(target, new Requests.InventoryAdjustment(0, null))).isInstanceOf(BusinessException.class);
        authenticate(seller.getId());
        assertThat(warehouseService.unlistInventory(target).quantity()).isEqualTo(5);
        assertThat(pointsService.ledger()).noneMatch(e -> e.changeType().equals(PointKind.LISTING_SALE_REWARD));
        authenticate(a.getId());
        assertThat(payments.pay(first.id()).status()).isEqualTo(PayState.PAID);
        assertThat(payments.pay(first.id()).status()).isEqualTo(PayState.PAID);
        assertThat(warehouseService.warehouse()).singleElement().satisfies(i -> assertThat(i.quantity()).isOne());
        var row = reservations.selectById(second.id());
        row.expiresAt = row.expiresAt.minusMinutes(6);
        reservations.updateById(row);
        SecurityContextHolder.clearContext();
        payments.expireDue();
        payments.expireDue();
        assertThat(reservations.selectById(second.id()).status).isEqualTo(PayState.EXPIRED);
        assertThat(inventory.selectById(batch).getQuantity()).isEqualTo(7);
        assertThat(inventory.selectById(other).getQuantity()).isEqualTo(2);
        authenticate(seller.getId());
        assertThat(pointsService.ledger()).filteredOn(e -> e.changeType().equals(PointKind.LISTING_SALE_REWARD)).hasSize(1);
    }

    @Test
    void lastItemAndPaymentCancellationRacesHaveOneWinner() throws Exception {
        Product p = product("只剩一件", 30, 1);
        List<String> ids = List.of(register("13941001105", "SNAPADMIN").getId(), register("13941001106", "SNAPADMIN").getId());
        var pool = Executors.newFixedThreadPool(2);
        try {
            var go = new CountDownLatch(1);
            var holds = ids.stream().map(id -> pool.submit(() -> {
                authenticate(id);
                go.await();
                try { return payments.reserve(reserveFlash(p, "last-" + id)).id(); }
                catch (BusinessException rejected) { return null; }
                finally { SecurityContextHolder.clearContext(); }
            })).toList();
            go.countDown();
            String one = holds.get(0).get(10, TimeUnit.SECONDS);
            String two = holds.get(1).get(10, TimeUnit.SECONDS);
            assertThat(one == null ^ two == null).isTrue();
            String winner = ids.get(one != null ? 0 : 1);
            String loser = ids.get(one == null ? 0 : 1);
            String hold = one == null ? two : one;
            authenticate(loser);
            assertThatThrownBy(() -> purchaseService.purchase(p.getId(), new Requests.Purchase("legacy", null, null)))
                    .isInstanceOf(BusinessException.class);
            var start = new CountDownLatch(1);
            var outcomes = List.of(true, false).stream().map(pay -> pool.submit(() -> {
                authenticate(winner);
                start.await();
                try { return (pay ? payments.pay(hold) : payments.cancel(hold)).status(); }
                finally { SecurityContextHolder.clearContext(); }
            })).toList();
            start.countDown();
            PayState status = outcomes.get(0).get(10, TimeUnit.SECONDS);
            assertThat(outcomes.get(1).get(10, TimeUnit.SECONDS)).isEqualTo(status);
            authenticate(winner);
            assertThat(payments.pending()).isEmpty();
            int sold = PayState.PAID.equals(status) ? 1 : 0;
            assertThat(orderService.orders(null).items()).hasSize(sold);
            assertThat(warehouseService.warehouse()).hasSize(sold);
            assertThat(products.selectById(p.getId()).getRemainingQuantity()).isEqualTo(1 - sold);
        } finally { pool.shutdownNow(); }
    }

    @Autowired com.snapbuy.modules.product.service.ProductService catalog;
    @Autowired OrderService orderService;
    @Autowired OperationLogService operationLogService;
    @Autowired NoticeService noticeService;
    @Autowired WarehouseService warehouseService;
    @Autowired ConfigService configService;
    @Autowired DashboardService dashboardService;
    @Autowired ProfileService profileService;
    @Autowired PointsService pointsService;
    @Autowired CouponService couponService;
    @Autowired MarketService marketService;
    @Autowired AuthService auth;
    @Autowired PurchaseService purchaseService;
    @Autowired UserAccountRepository users;
    @Autowired ProductRepository products;
    @Autowired CouponRepository coupons;
    @Autowired InventoryRepository inventory;
    @Autowired InventoryOrderRepository inventoryOrders;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    @Autowired com.fasterxml.jackson.databind.ObjectMapper json;

    @Autowired com.snapbuy.modules.operation.mapper.SpendingMapper spending;

    @AfterEach
    void verifyCommittedSpending() {
        SecurityContextHolder.clearContext();
        assertThat(spending.mismatchedBuyers()).isZero();
        assertThat(spending.total()).isEqualByComparingTo(inventoryOrders.sumSimulatedPaid());
        assertThat(spending.ranking()).extracting(row -> row.userId())
                .containsExactlyElementsOf(inventoryOrders.topUserSpending().stream().map(row -> row.userId()).toList());
    }

    @Test
    void adminCanSeeAllOrdersAndRegularUserCannot() {
        UserAccount buyer = register("13941110001", "SNAPADMIN");
        Product product = product("Admin order list item", 80, 2);
        authenticate(buyer.getId());
        purchaseService.purchase(product.getId(), new Requests.Purchase("admin-order-list", BigDecimal.ZERO, null));

        authenticate(users.findByPhone("13800000000").orElseThrow().getId());
        assertThat(orderService.adminOrders(null).items()).singleElement().satisfies(order -> {
            assertThat(order.orderType()).isEqualTo(OrderKind.FLASH_SALE);
            assertThat(order.buyerId()).isEqualTo(buyer.getId());
            assertThat(order.buyerNickname()).isEqualTo(buyer.getNickname());
            assertThat(order.buyerPhone()).isEqualTo(buyer.getPhone());
            assertThat(order.sellerId()).isNull();
            assertThat(order.sellerPhone()).isEqualTo("—");
            assertThat(order.productName()).isEqualTo(product.getName());
            assertThat(order.quantity()).isEqualTo(1);
        });
        assertThat(orderService.adminOrders(new Requests.AdminOrderFilter("", OrderKind.FLASH_SALE, product.getName(), "")).items()).hasSize(1);
        assertThat(orderService.adminOrders(new Requests.AdminOrderFilter("999999", null, "", "")).items()).isEmpty();
        assertThat(orderService.adminOrders(new Requests.AdminOrderFilter("", OrderKind.MARKETPLACE, "", "")).items()).isEmpty();

        authenticate(buyer.getId());
        assertThatThrownBy(() -> orderService.adminOrders(null).items()).isInstanceOf(BusinessException.class)
                .hasMessageContaining("需要管理员权限");
    }

    @Test
    void dashboardTotalsSimulatedPaidAcrossFlashSalesAndMarketplaceOrders() {
        long suffix = Math.floorMod(System.nanoTime(), 89_999_998L) + 10_000_000L;
        String adminId = users.findByPhone("13800000000").orElseThrow().getId();
        authenticate(adminId);
        BigDecimal before = dashboardService.dashboard().consumptionTotal();

        var today = dashboardService.dashboardAnalytics().lastSevenDays().get(6);
        UserAccount seller = register("139" + suffix, "SNAPADMIN");
        UserAccount buyer = register("139" + (suffix + 1), "SNAPADMIN");
        Product product = product("Dashboard spending total", 100, 3);
        authenticate(seller.getId());
        String inventoryId = purchaseService.purchase(product.getId(),
                new Requests.Purchase("dashboard-spend-flash", BigDecimal.ZERO, null, null, 3)).inventoryId();
        var listing = warehouseService.listInventory(inventoryId,
                new Requests.Listing(new BigDecimal("120.00"), RewardKind.POINTS));

        authenticate(buyer.getId());
        var quote = marketService.marketItem(listing.id());
        marketService.buyListing(listing.id(), quote.updatedAt(), BigDecimal.valueOf(2));

        authenticate(adminId);
        assertThat(dashboardService.dashboard().consumptionTotal())
                .isEqualByComparingTo(before.add(new BigDecimal("540.00")));
        var after = dashboardService.dashboardAnalytics().lastSevenDays().get(6);
        assertThat(after.soldQuantity()).isEqualTo(today.soldQuantity() + 5);
        assertThat(after.spending()).isEqualByComparingTo(today.spending().add(new BigDecimal("540.00")));
        var order = inventoryOrders.selectOne(Wrappers.<InventoryOrder>lambdaQuery()
                .eq(InventoryOrder::getBuyerId, seller.getId()));
        assertThat(order.getQuantity()).isEqualTo(3);
        assertThatThrownBy(() -> jdbc.update("update inventory_orders set quantity=4 where id=? and is_delete=0", order.getId()))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    @Test
    void purchaseUsesDiscountsAndRequestRetryDoesNotDuplicateInventory() {
        UserAccount buyer = register("13941111111", "SNAPADMIN");
        buyer.setPoints(new BigDecimal("50")); users.save(buyer);
        Coupon coupon = new Coupon(); coupon.setOwnerId(buyer.getId()); coupon.setAmount(new BigDecimal("20")); coupons.save(coupon);
        Product product = product("Purchase test item", 2_000, 1);
        authenticate(buyer.getId());

        Requests.Purchase request = new Requests.Purchase("purchase-retry-test", new BigDecimal("10"), coupon.getId());
        var first = purchaseService.purchase(product.getId(), request);
        var retry = purchaseService.purchase(product.getId(), request);

        assertThat(first.simulatedPayable()).isEqualByComparingTo("1979.00");
        assertThat(first.pointsBalance()).isEqualByComparingTo("19830.00");
        assertThat(retry.inventoryId()).isEqualTo(first.inventoryId());
        assertThat(noticeService.notices()).singleElement().satisfies(notice -> {
            assertThat(notice.title()).isEqualTo("抢购成功");
            assertThat(notice.content()).contains(product.getName(), "1979.00");
            assertThat(notice.read()).isFalse();
        });
        assertThat(inventory.findByOwnerIdOrderByCreatedAtDesc(buyer.getId())).filteredOn(i -> product.getId().equals(i.getProductId())).hasSize(1);
        assertThat(products.findById(product.getId()).orElseThrow().getRemainingQuantity()).isZero();
        assertThat(coupons.findById(coupon.getId()).orElseThrow().isUsed()).isTrue();
        assertThatThrownBy(() -> purchaseService.purchase(product.getId(), new Requests.Purchase("purchase-retry-test", BigDecimal.ZERO, null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("不同的商品或抵扣选项");
    }

    @Test
    void purchaseQuantityIsStoredAndCannotExceedRemainingStock() {
        UserAccount buyer = register("13941112222", "SNAPADMIN");
        Product product = product("Multi quantity item", 25, 5);
        authenticate(buyer.getId());

        var receipt = purchaseService.purchase(product.getId(),
                new Requests.Purchase("quantity-purchase", BigDecimal.ZERO, null, null, 3));

        assertThat(receipt.quantity()).isEqualTo(3);
        assertThat(receipt.originalPrice()).isEqualByComparingTo("75.00");
        assertThat(inventory.findById(receipt.inventoryId()).orElseThrow().getQuantity()).isEqualTo(3);
        assertThat(products.findById(product.getId()).orElseThrow().getRemainingQuantity()).isEqualTo(2);
        assertThat(noticeService.notices()).singleElement().satisfies(notice ->
                assertThat(notice.content()).contains("3 件", product.getName()));
        assertThatThrownBy(() -> purchaseService.purchase(product.getId(),
                new Requests.Purchase("quantity-over-stock", BigDecimal.ZERO, null, null, 3)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("库存不足");
        assertThat(products.findById(product.getId()).orElseThrow().getRemainingQuantity()).isEqualTo(2);
    }

    @Test
    void ownerCanListAndUnlistInventoryWithConfiguredRewardAndBuyerSeesSellerNickname() {
        long suffix = Math.floorMod(System.nanoTime(), 89_999_998L) + 10_000_000L;
        UserAccount seller = register("139" + suffix, "SNAPADMIN");
        Product product = product("Listing by owner", 100, 1);
        authenticate(seller.getId());
        var receipt = purchaseService.purchase(product.getId(), new Requests.Purchase("owner-listing", BigDecimal.ZERO, null));
        var inventoryId = receipt.inventoryId();

        var listed = warehouseService.listInventory(inventoryId,
                new Requests.Listing(new BigDecimal("100.00"), RewardKind.POINTS));
        assertThat(listed.status()).isEqualTo(StockState.LISTED);
        assertThat(listed.listingPrice()).isEqualByComparingTo("100.00");
        assertThat(profileService.profile().points()).isEqualByComparingTo("1000.00");
        assertThat(pointsService.ledger()).noneMatch(row -> row.changeType().equals(PointKind.LISTING_FEE_RETURN));

        assertThatThrownBy(() -> warehouseService.listInventory(inventoryId,
                new Requests.Listing(new BigDecimal("100.00"), RewardKind.POINTS)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("不能上架");
        assertThat(listed.id()).isNotEqualTo(inventoryId);
        warehouseService.unlistInventory(listed.id());
        assertThat(warehouseService.warehouse()).singleElement().satisfies(item -> assertThat(item.status()).isEqualTo(StockState.OWNED));

        var secondListing = warehouseService.listInventory(inventoryId, new Requests.Listing(new BigDecimal("100.00"), RewardKind.COUPON));
        assertThat(couponService.coupons()).isEmpty();

        UserAccount buyer = register("139" + (suffix + 1), "SNAPADMIN");
        authenticate(buyer.getId());
        assertThat(marketService.marketItem(secondListing.id()).sellerNickname()).isEqualTo(seller.getNickname());
        assertThatThrownBy(() -> warehouseService.listInventory(inventoryId,
                new Requests.Listing(new BigDecimal("100.00"), RewardKind.POINTS)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("只能上架自己的库存");
        assertThatThrownBy(() -> warehouseService.unlistInventory(inventoryId))
                .isInstanceOf(BusinessException.class).hasMessageContaining("自己的库存");

        authenticate(seller.getId());
        Product couponProduct = product("Coupon listing by owner", 100, 1);
        var couponInventoryId = purchaseService.purchase(couponProduct.getId(),
                new Requests.Purchase("owner-listing-coupon", BigDecimal.ZERO, null)).inventoryId();
        warehouseService.listInventory(couponInventoryId, new Requests.Listing(new BigDecimal("100.00"), RewardKind.COUPON));
        assertThat(couponService.coupons()).isEmpty();
    }

    @Test
    void ownerCanListPartOfInventoryWithoutExceedingStockOrRepeatingFirstListingReward() {
        UserAccount seller = register("13941113333", "SNAPADMIN");
        Product product = product("Partial listing test", 100, 4);
        authenticate(seller.getId());
        String inventoryId = purchaseService.purchase(product.getId(),
                new Requests.Purchase("partial-listing-purchase", BigDecimal.ZERO, null, null, 4)).inventoryId();
        BigDecimal pointsBeforeListing = profileService.profile().points();

        var listed = warehouseService.listInventory(inventoryId,
                new Requests.Listing(new BigDecimal("100.00"), RewardKind.POINTS, 2));

        assertThat(listed.quantity()).isEqualTo(2);
        assertThat(warehouseService.warehouse()).extracting(item -> item.quantity()).containsExactlyInAnyOrder(2, 2);
        assertThat(profileService.profile().points()).isEqualByComparingTo(pointsBeforeListing);
        String remainingInventoryId = warehouseService.warehouse().stream().filter(item -> StockState.OWNED.equals(item.status()))
                .findFirst().orElseThrow().id();
        assertThatThrownBy(() -> warehouseService.listInventory(remainingInventoryId,
                new Requests.Listing(new BigDecimal("100.00"), RewardKind.POINTS, 3)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("超过当前库存");
        assertThat(warehouseService.listInventory(remainingInventoryId,
                new Requests.Listing(new BigDecimal("100.00"), RewardKind.POINTS, 1)).quantity()).isEqualTo(1);
        assertThat(profileService.profile().points()).isEqualByComparingTo(pointsBeforeListing);
        assertThat(warehouseService.warehouse()).extracting(item -> item.quantity()).containsExactlyInAnyOrder(1, 1, 2);
    }

    @Test
    void retryUsesTheOriginalOrderAfterSplittingAndResellingTheEntireBatch() {
        UserAccount seller = register("13941112223", "SNAPADMIN");
        UserAccount buyer = register("13941112224", "SNAPADMIN");
        Product product = product("Retry resale", 100, 8);
        authenticate(seller.getId());
        var request = new Requests.Purchase("retry-resale", BigDecimal.ZERO, null, null, 8);
        var receipt = purchaseService.purchase(product.getId(), request);
        var arrival = inventory.findById(receipt.inventoryId()).orElseThrow().getCreatedAt();
        var part = warehouseService.listInventory(receipt.inventoryId(),
                new Requests.Listing(new BigDecimal("80"), RewardKind.POINTS, 3));
        assertThat(part.createdAt()).isEqualTo(arrival);
        assertThat(purchaseService.purchase(product.getId(), request).quantity()).isEqualTo(8);
        assertThatThrownBy(() -> purchaseService.purchase(product.getId(),
                new Requests.Purchase("retry-resale", BigDecimal.ZERO, null, null, 5)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("购买数量");

        warehouseService.unlistInventory(part.id());
        var all = warehouseService.listInventory(receipt.inventoryId(),
                new Requests.Listing(new BigDecimal("80"), RewardKind.POINTS, 8));
        authenticate(buyer.getId());
        var received = marketService.buyListing(all.id(), marketService.marketItem(all.id()).updatedAt(), BigDecimal.valueOf(8));
        assertThat(received.createdAt()).isAfter(arrival);
        authenticate(seller.getId());
        var retry = purchaseService.purchase(product.getId(), request);
        assertThat(retry.originalPrice()).isEqualByComparingTo("800");
        assertThat(retry.discount()).isEqualByComparingTo("0");
        assertThat(warehouseService.warehouse()).isEmpty();
        assertThat(orderService.orders(null).items()).hasSize(1);
    }

    @Test
    void unlistingMergesTheUnsoldQuantityBackIntoTheOwnedStock() {
        long suffix = Math.floorMod(System.nanoTime(), 89_999_998L) + 10_000_000L;
        UserAccount seller = register("139" + suffix, "SNAPADMIN");
        UserAccount buyer = register("139" + (suffix + 1), "SNAPADMIN");
        Product product = product("Merge stock on unlist", 100, 8);

        authenticate(seller.getId());
        String inventoryId = purchaseService.purchase(product.getId(),
                new Requests.Purchase("merge-stock-purchase", BigDecimal.ZERO, null, null, 8)).inventoryId();
        var listing = warehouseService.listInventory(inventoryId,
                new Requests.Listing(new BigDecimal("80.00"), RewardKind.POINTS, 4));

        authenticate(buyer.getId());
        var quote = marketService.marketItem(listing.id());
        marketService.buyListing(listing.id(), quote.updatedAt(), BigDecimal.ONE);

        authenticate(seller.getId());
        var restored = warehouseService.unlistInventory(listing.id());
        assertThat(restored.id()).isEqualTo(inventoryId);
        assertThat(restored.quantity()).isEqualTo(7);
        assertThat(restored.status()).isEqualTo(StockState.OWNED);
        assertThat(warehouseService.warehouse()).filteredOn(item -> item.productId().equals(product.getId()))
                .singleElement().satisfies(item -> {
                    assertThat(item.quantity()).isEqualTo(7);
                    assertThat(item.status()).isEqualTo(StockState.OWNED);
                });
    }

    @Test
    void listingCanBeUnlistedRelistedAndPartiallyPurchasedWithNotices() throws InterruptedException {
        long suffix = Math.floorMod(System.nanoTime(), 89_999_998L) + 10_000_000L;
        UserAccount seller = register("139" + suffix, "SNAPADMIN");
        UserAccount buyer = register("139" + (suffix + 1), "SNAPADMIN");
        Product product = product("Listing lifecycle", 100, 3);

        authenticate(seller.getId());
        String originalId = purchaseService.purchase(product.getId(),
                new Requests.Purchase("listing-lifecycle-purchase", BigDecimal.ZERO, null, null, 3)).inventoryId();
        var listed = warehouseService.listInventory(originalId,
                new Requests.Listing(new BigDecimal("80.00"), RewardKind.POINTS, 2));
        assertThat(listed.quantity()).isEqualTo(2);
        assertThat(listed.listedAt()).isNotNull();
        assertThat(listed.createdAt()).isNotNull();
        assertThat(warehouseService.warehouse()).extracting(item -> item.quantity()).containsExactlyInAnyOrder(1, 2);

        var unlisted = warehouseService.unlistInventory(listed.id());
        assertThat(unlisted.status()).isEqualTo(StockState.OWNED);
        assertThat(unlisted.online()).isFalse();
        assertThat(unlisted.quantity()).isEqualTo(3);
        assertThat(warehouseService.warehouse()).filteredOn(item -> item.productId().equals(product.getId()))
                .singleElement().satisfies(item -> assertThat(item.quantity()).isEqualTo(3));
        assertThatThrownBy(() -> warehouseService.unlistInventory(listed.id()))
                .isInstanceOf(BusinessException.class).hasMessageContaining("不在售");
        authenticate(buyer.getId());
        assertThatThrownBy(() -> marketService.marketItem(listed.id()))
                .isInstanceOf(BusinessException.class).hasMessageContaining("已下架");

        authenticate(seller.getId());
        Thread.sleep(10);
        var relisted = warehouseService.listInventory(unlisted.id(),
                new Requests.Listing(new BigDecimal("80.00"), RewardKind.COUPON, 2));
        assertThat(unlisted.listedAt()).isNull();
        assertThat(relisted.listedAt()).isAfter(listed.listedAt());
        assertThat(couponService.coupons()).isEmpty();

        authenticate(buyer.getId());
        var quote = marketService.marketItem(relisted.id());
        var bought = marketService.buyListing(relisted.id(), quote.updatedAt(), BigDecimal.ONE);
        assertThat(bought.ownerId()).isEqualTo(buyer.getId());
        assertThat(bought.status()).isEqualTo(StockState.OWNED);
        assertThat(noticeService.notices()).singleElement().satisfies(notice -> {
            assertThat(notice.title()).isEqualTo("购买完成");
            assertThat(notice.content()).contains("1 件", product.getName());
        });

        authenticate(seller.getId());
        assertThat(inventory.findById(relisted.id()).orElseThrow().getQuantity()).isEqualTo(1);
        assertThat(inventory.findById(relisted.id()).orElseThrow().getStatus()).isEqualTo(StockState.LISTED);
        assertThat(noticeService.notices()).extracting(notice -> notice.title())
                .contains("抢购成功", "上架商品已售出");
        assertThat(noticeService.notices()).filteredOn(notice -> "上架商品已售出".equals(notice.title()))
                .singleElement().satisfies(notice -> assertThat(notice.content()).contains(buyer.getNickname(), "1 件", product.getName()));

        authenticate(buyer.getId());
        var finalQuote = marketService.marketItem(relisted.id());
        marketService.buyListing(relisted.id(), finalQuote.updatedAt(), BigDecimal.ONE);
        assertThatThrownBy(() -> marketService.marketItem(relisted.id()))
                .isInstanceOf(BusinessException.class).hasMessageContaining("已下架");
        assertThat(warehouseService.warehouse()).extracting(item -> item.quantity()).contains(1, 1);
    }

    @Test
    void unlistingReturnsSoldRemainderToItsExactPurchaseOrderBatch() {
        UserAccount seller = register("13948881111", "SNAPADMIN");
        UserAccount buyer = register("13948881112", "SNAPADMIN");
        Product product = product("Same product, separate batches", 100, 13);
        authenticate(seller.getId());
        String batchAId = purchaseService.purchase(product.getId(),
                new Requests.Purchase("batch-a", BigDecimal.ZERO, null, null, 8)).inventoryId();
        String batchBId = purchaseService.purchase(product.getId(),
                new Requests.Purchase("batch-b", BigDecimal.ZERO, null, null, 5)).inventoryId();
        String batchAOrder = inventory.findById(batchAId).orElseThrow().getOrderId();
        String batchBOrder = inventory.findById(batchBId).orElseThrow().getOrderId();
        assertThat(batchAOrder).isNotNull().isNotEqualTo(batchBOrder);

        var listed = warehouseService.listInventory(batchAId,
                new Requests.Listing(new BigDecimal("120.00"), RewardKind.POINTS, 4));
        authenticate(buyer.getId());
        var quote = marketService.marketItem(listed.id());
        var bought = marketService.buyListing(listed.id(), quote.updatedAt(), BigDecimal.ONE);
        String marketOrder = inventory.findById(bought.id()).orElseThrow().getOrderId();
        assertThat(marketOrder).isNotNull().isNotEqualTo(batchAOrder).isNotEqualTo(batchBOrder);
        assertThat(inventoryOrders.findById(marketOrder).orElseThrow().getOrderType()).isEqualTo(OrderKind.MARKETPLACE);
        var filter = new Requests.WarehouseFilter(product.getName(), StockState.OWNED, null, null, 1, 6);
        assertThat(warehouseService.warehouse(filter).items()).singleElement().satisfies(item -> {
            assertThat(item.id()).isEqualTo(bought.id());
            assertThat(item.orderType()).isEqualTo(OrderKind.MARKETPLACE);
            assertThat(item.sourceType()).isEqualTo(Origin.MARKETPLACE);
            assertThat(item.sellerNickname()).isEqualTo(seller.getNickname());
            assertThat(item.sellerPhone()).isEqualTo(seller.getPhone());
        });

        authenticate(seller.getId());
        var returned = warehouseService.unlistInventory(listed.id());
        assertThat(returned.id()).isEqualTo(batchAId);
        assertThat(inventory.findById(returned.id()).orElseThrow().getOrderId()).isEqualTo(batchAOrder);
        assertThat(returned.quantity()).isEqualTo(7);
        assertThat(inventory.findById(batchBId).orElseThrow().getQuantity()).isEqualTo(5);
        assertThat(inventory.findById(batchBId).orElseThrow().getOrderId()).isEqualTo(batchBOrder);
        assertThat(orderService.orders(null).items()).filteredOn(order -> order.orderType().equals(OrderKind.FLASH_SALE)).hasSize(2);
        assertThat(warehouseService.warehouse(filter).items()).hasSize(2).allSatisfy(item -> {
            assertThat(item.orderType()).isEqualTo(OrderKind.FLASH_SALE);
            assertThat(item.sourceType()).isEqualTo(Origin.FLASH_SALE);
            assertThat(item.sellerNickname()).isNull();
            assertThat(item.sellerPhone()).isNull();
        });

        authenticate(buyer.getId());
        assertThat(orderService.orders(null).items()).singleElement().satisfies(order -> {
            assertThat(order.id()).isEqualTo(marketOrder);
            assertThat(order.orderType()).isEqualTo(OrderKind.MARKETPLACE);
            assertThat(order.buyerId()).isEqualTo(buyer.getId());
            assertThat(order.buyerPhone()).isEqualTo(buyer.getPhone());
            assertThat(order.sellerId()).isEqualTo(seller.getId());
            assertThat(order.sellerNickname()).isEqualTo(seller.getNickname());
            assertThat(order.sellerPhone()).isEqualTo(seller.getPhone());
            assertThat(order.productName()).isEqualTo(product.getName());
            assertThat(order.quantity()).isEqualTo(1);
            assertThat(order.simulatedPaid()).isEqualByComparingTo("120.00");
        });

        UserAccount recipient = register("13948881113", "SNAPADMIN");
        authenticate(users.findByPhone("13800000000").orElseThrow().getId());
        warehouseService.transfer(bought.id(), new Requests.Transfer(recipient.getId(), 1, null));
        authenticate(recipient.getId());
        assertThat(warehouseService.warehouse(filter).items()).singleElement().satisfies(item -> {
            assertThat(item.orderType()).isEqualTo(OrderKind.MARKETPLACE);
            assertThat(item.sourceType()).isEqualTo(Origin.TRANSFER);
            assertThat(item.sellerNickname()).isNull();
            assertThat(item.sellerPhone()).isNull();
        });
    }

    @Test
    void orderNumberRoundTripsAsTextForBothRoles() {
        UserAccount buyer = register("13948881200", "SNAPADMIN");
        authenticate(buyer.getId());
        purchaseService.purchase(product("Order digits", 10, 1).getId(),
                new Requests.Purchase("order-digits", BigDecimal.ZERO, null));
        var order = orderService.orders(null).items().get(0);
        String number = order.id().toString();
        assertThat(json.valueToTree(order).get("id").textValue()).isEqualTo(number);
        var query = new Requests.OrderFilter(number, OrderKind.FLASH_SALE, " DER dig ", 1, 5);
        assertThat(orderService.orders(query).totalElements()).isEqualTo(1);
        assertThat(orderService.orders(new Requests.OrderFilter(null, OrderKind.MARKETPLACE, null, 1, 5)).items()).isEmpty();
        assertThat(orderService.orders(new Requests.OrderFilter(null, null, "unknown", 1, 5)).items()).isEmpty();
        assertThat(orderService.orders(new Requests.OrderFilter(number.substring(0, 10), null, null, 1, 5)).items()).isEmpty();
        authenticate(buyer.getInviterId());
        assertThat(orderService.orders(query).items()).isEmpty();
        var result = orderService.adminOrders(new Requests.AdminOrderFilter(number, null, "", "")).items();
        assertThat(result).singleElement().satisfies(row ->
                assertThat(json.valueToTree(row).get("id").textValue()).isEqualTo(number));
    }

    @Test
    void simultaneousSplitSalesShareOneRewardAndAdminRestoresOnlyTheUnsoldBatch() throws Exception {
        UserAccount seller = register("13948881201", "SNAPADMIN");
        UserAccount buyer = register("13948881202", "SNAPADMIN");
        UserAccount other = register("13948881203", "SNAPADMIN");
        Product product = product("Split reward", 20, 8);
        authenticate(seller.getId());
        String first = purchaseService.purchase(product.getId(),
                new Requests.Purchase("split-first", BigDecimal.ZERO, null, null, 6)).inventoryId();
        String second = purchaseService.purchase(product.getId(),
                new Requests.Purchase("split-second", BigDecimal.ZERO, null, null, 2)).inventoryId();
        var a = warehouseService.listInventory(first, new Requests.Listing(BigDecimal.valueOf(300), RewardKind.POINTS, 2));
        var b = warehouseService.listInventory(first, new Requests.Listing(BigDecimal.valueOf(300), RewardKind.COUPON, 1));
        authenticate(buyer.getId());
        var quotes = List.of(marketService.marketItem(a.id()), marketService.marketItem(b.id()));
        var ready = new CountDownLatch(2);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var results = quotes.stream().map(quote -> pool.submit(() -> {
                authenticate(quote.id().equals(a.id()) ? buyer.getId() : other.getId());
                try {
                    ready.countDown();
                    assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
                    return marketService.buyListing(quote.id(), quote.updatedAt(), BigDecimal.ONE);
                } finally { SecurityContextHolder.clearContext(); }
            })).toList();
            for (var result : results) assertThat(result.get(10, TimeUnit.SECONDS).quantity()).isOne();
        } finally { pool.shutdownNow(); }
        authenticate(seller.getId());
        var notices = noticeService.notices().stream().filter(n -> n.title().equals("上架商品已售出")).toList();
        assertThat(notices).hasSize(2).filteredOn(n -> n.content().contains("首次售出奖励")).hasSize(1);
        assertThat(pointsService.ledger().stream().filter(l -> l.changeType().equals(PointKind.LISTING_SALE_REWARD)).count()
                + couponService.coupons().size()).isOne();
        authenticate(seller.getInviterId());
        var restored = warehouseService.forceListing(a.id(), false);
        assertThat(restored.id()).isEqualTo(first);
        assertThat(restored.quantity()).isEqualTo(4);
        assertThat(restored.online()).isFalse();
        assertThat(restored.listingPrice()).isNull();
        assertThat(inventory.findById(first).orElseThrow().isListingRewardGranted()).isTrue();
        assertThat(inventory.findById(second).orElseThrow().isListingRewardGranted()).isFalse();
        assertThat(warehouseService.userInventory(seller.getId())).extracting(i -> i.quantity()).containsExactlyInAnyOrder(4, 2);
    }

    @Test
    void transferSharesOriginalRewardButResaleCreatesNewEligibility() {
        var a = register("13948881301", "SNAPADMIN");
        var b = register("13948881302", "SNAPADMIN");
        var c = register("13948881303", "SNAPADMIN");
        var product = product("Shared reward", 100, 2);
        authenticate(a.getId());
        var item = purchaseService.purchase(product.getId(), new Requests.Purchase("shared", BigDecimal.ZERO, null, null, 2));
        authenticate(a.getInviterId());
        warehouseService.transfer(item.inventoryId(), new Requests.Transfer(b.getId(), 1, "部分转移"));
        var request = new Requests.Listing(BigDecimal.TEN, RewardKind.COUPON, 1);
        authenticate(a.getId());
        var first = warehouseService.listInventory(item.inventoryId(), request);
        authenticate(b.getId());
        var second = warehouseService.listInventory(warehouseService.warehouse().get(0).id(), request);
        authenticate(c.getId());
        var bought = marketService.buyListing(first.id(), first.updatedAt(), BigDecimal.ONE);
        var current = inventory.selectById(second.id());
        marketService.buyListing(second.id(), current.getUpdatedAt(), BigDecimal.ONE);
        assertThat(coupons.findByOwnerIdOrderByCreatedAtDesc(a.getId())).hasSize(1);
        assertThat(coupons.findByOwnerIdOrderByCreatedAtDesc(b.getId())).isEmpty();
        var resale = warehouseService.listInventory(bought.id(), request);
        authenticate(b.getId());
        marketService.buyListing(resale.id(), resale.updatedAt(), BigDecimal.ONE);
        assertThat(coupons.findByOwnerIdOrderByCreatedAtDesc(c.getId())).hasSize(1);
    }

    @Test
    void twoTransfersOfOneOrderNeverMergeOnUnlist() {
        var owner = register("13948881214", "SNAPADMIN");
        var recipient = register("13948881215", "SNAPADMIN");
        var product = product("Two transfers", 100, 6);
        authenticate(owner.getId());
        var sale = purchaseService.purchase(product.getId(), new Requests.Purchase("two-transfers", BigDecimal.ZERO, null, null, 6));
        authenticate(owner.getInviterId());
        for (int qty : List.of(2, 3))
            warehouseService.transfer(sale.inventoryId(), new Requests.Transfer(recipient.getId(), qty, "分批转入"));
        authenticate(recipient.getId());
        var rows = inventory.findByOwnerIdOrderByCreatedAtDesc(recipient.getId());
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).getBatchId()).isNotEqualTo(rows.get(1).getBatchId());
        for (var row : rows) {
            var listed = warehouseService.listInventory(row.getId(), new Requests.Listing(BigDecimal.TEN, RewardKind.POINTS, 1));
            var restored = warehouseService.unlistInventory(listed.id());
            assertThat(restored.id()).isEqualTo(row.getId());
            assertThat(restored.quantity()).isEqualTo(row.getQuantity());
        }
    }

    @Test
    void returnedTransferStaysSeparateFromOriginalPurchaseUntilResold() {
        UserAccount buyer = register("13948881114", "SNAPADMIN");
        UserAccount recipient = register("13948881115", "SNAPADMIN");
        String adminId = users.findByPhone("13800000000").orElseThrow().getId();
        Product product = product("Transfer batch", 100, 5);
        authenticate(buyer.getId());
        var purchase = purchaseService.purchase(product.getId(),
                new Requests.Purchase("transfer-batch", BigDecimal.ZERO, null, null, 5));
        authenticate(adminId);
        warehouseService.transfer(purchase.inventoryId(), new Requests.Transfer(recipient.getId(), 2, null));
        authenticate(recipient.getId());
        var moved = warehouseService.warehouse().get(0);
        assertThat(moved.sourceType()).isEqualTo(Origin.TRANSFER);
        authenticate(adminId);
        warehouseService.transfer(moved.id(), new Requests.Transfer(buyer.getId(), 2, null));
        authenticate(buyer.getId());
        var returned = warehouseService.warehouse().stream().filter(i -> i.sourceType() == Origin.TRANSFER)
                .findFirst().orElseThrow();
        assertThat(returned.id()).isNotIn(moved.id(), purchase.inventoryId());
        assertThat(inventory.findById(moved.id()).orElseThrow().getQuantity()).isZero();
        var listing = warehouseService.listInventory(returned.id(), new Requests.Listing(BigDecimal.TEN, RewardKind.POINTS, 1));
        assertThat(warehouseService.warehouse()).filteredOn(i -> i.id().equals(listing.id()))
                .singleElement().satisfies(i -> assertThat(i.sourceType()).isEqualTo(Origin.TRANSFER));
        assertThat(warehouseService.unlistInventory(listing.id()).id()).isEqualTo(returned.id());
        var relisted = warehouseService.listInventory(returned.id(), new Requests.Listing(BigDecimal.TEN, RewardKind.POINTS, 1));
        authenticate(adminId);
        assertThat(warehouseService.forceListing(relisted.id(), false).id()).isEqualTo(returned.id());
        authenticate(buyer.getId());
        assertThat(warehouseService.warehouse()).extracting(i -> i.sourceType() + ":" + i.quantity())
                .containsExactlyInAnyOrder("FLASH_SALE:3", "TRANSFER:2");
        var resale = warehouseService.listInventory(returned.id(), new Requests.Listing(BigDecimal.TEN, RewardKind.POINTS, 2));
        authenticate(recipient.getId());
        var quote = marketService.marketItem(resale.id());
        marketService.buyListing(resale.id(), quote.updatedAt(), BigDecimal.valueOf(2));
        assertThat(warehouseService.warehouse()).singleElement()
                .satisfies(i -> assertThat(i.sourceType()).isEqualTo(Origin.MARKETPLACE));
    }

    @Test
    void priceChangeRequiresReconfirmationAndRewardRateDoesNotAffectRedemption() {
        UserAccount buyer = register("13945555555", "SNAPADMIN");
        buyer.setPoints(new BigDecimal("100")); users.save(buyer);
        Product product = product("Price check", 99, 1);
        authenticate(buyer.getId());
        assertThatThrownBy(() -> purchaseService.purchase(product.getId(),
                new Requests.Purchase("changed", new BigDecimal("100"), null, new BigDecimal("80"))))
                .isInstanceOf(BusinessException.class).hasMessageContaining("价格已变化");
        assertThat(warehouseService.warehouse()).isEmpty();
        assertThatThrownBy(() -> purchaseService.purchase(product.getId(),
                new Requests.Purchase("over-budget", new BigDecimal("100.01"), null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("积分不足");
        assertThat(noticeService.notices()).isEmpty();
        assertThat(profileService.profile().points()).isEqualByComparingTo("100");

        authenticate(buyer.getInviterId());
        var original = configService.adminSettings();
        try {
            configService.update(new Requests.BusinessSettings(new BigDecimal("20"), original.invitePointsPerYuan(), original.couponAmount()));
            authenticate(buyer.getId());
            var receipt = purchaseService.purchase(product.getId(),
                    new Requests.Purchase("confirmed", new BigDecimal("100"), null, new BigDecimal("99.00")));
            assertThat(receipt.simulatedPayable()).isEqualByComparingTo("89");
            assertThat(receipt.pointsBalance()).isEqualByComparingTo("1780");
        } finally {
            authenticate(buyer.getInviterId());
            configService.update(new Requests.BusinessSettings(original.purchasePointsPerYuan(), original.invitePointsPerYuan(), original.couponAmount()));
        }
    }

    @Test
    void selfTransferAndRemovedInventoryCannotCreatePhantomStock() {
        UserAccount buyer = register("13946666666", "SNAPADMIN");
        authenticate(buyer.getId());
        String id = purchaseService.purchase(product("Stock check", 50, 1).getId(),
                new Requests.Purchase("stock", BigDecimal.ZERO, null)).inventoryId();
        authenticate(buyer.getInviterId());
        warehouseService.adjust(id, new Requests.InventoryAdjustment(2, null));
        assertThat(operationLogService.operations()).anySatisfy(log -> {
            assertThat(log.targetId()).isEqualTo(id);
            assertThat(log.action()).isEqualTo(AuditAction.ADJUST);
            assertThat(log.detail()).contains("Stock check", "1 调整为 2").doesNotContain("库存 ID");
        });
        long before = dashboardService.dashboard().inventoryItems();
        assertThatThrownBy(() -> warehouseService.transfer(id, new Requests.Transfer(buyer.getId(), 1, null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("持有人");
        assertThat(warehouseService.userInventory(buyer.getId())).singleElement().satisfies(item -> assertThat(item.quantity()).isEqualTo(2));
        warehouseService.removeInventory(id);
        assertThat(warehouseService.userInventory(buyer.getId())).isEmpty();
        assertThat(dashboardService.dashboard().inventoryItems()).isEqualTo(before - 1);
        assertThatThrownBy(() -> warehouseService.adjust(id, new Requests.InventoryAdjustment(5, null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("已移除");
        authenticate(buyer.getId());
        assertThat(noticeService.notices()).extracting(n -> n.title()).containsExactly("抢购成功");
        assertThat(warehouseService.warehouse()).isEmpty();
    }

    @Test
    void liveProductCannotBeDeletedUntilTakenOffline() {
        authenticate(register("13941234124", "SNAPADMIN").getInviterId());
        String id = product("开抢中商品", 100, 2).getId();
        assertThatThrownBy(() -> catalog.deleteProduct(id)).isInstanceOf(BusinessException.class)
                .hasMessageContaining("正在开抢的商品不可删除");
        assertThat(catalog.get(id).saleStatus()).isEqualTo(SaleState.ON_SALE);

        catalog.setProductOnline(id, false);
        catalog.deleteProduct(id);
        assertThat(products.findById(id)).isEmpty();
    }

    @Test
    void onlyScheduledProductsCanBeEdited() {
        UserAccount buyer = register("13941234123", "SNAPADMIN");
        authenticate(buyer.getInviterId());
        var plan = new Requests.ProductForm("待抢商品", "/image", "", BigDecimal.TEN, 2, LocalDateTime.now().plusHours(1), true);
        String id = catalog.createProduct(plan).id();
        catalog.setProductOnline(id, false);
        assertThatThrownBy(() -> catalog.updateProduct(id, plan)).isInstanceOf(BusinessException.class).hasMessageContaining("仅待开抢");
        catalog.setProductOnline(id, true);
        var now = new Requests.ProductForm("开抢商品", "/image", "", BigDecimal.ONE, 1, LocalDateTime.now().minusMinutes(1), true);
        assertThat(catalog.updateProduct(id, now).saleStatus()).isEqualTo(SaleState.ON_SALE);
        assertThatThrownBy(() -> catalog.updateProduct(id, plan)).isInstanceOf(BusinessException.class).hasMessageContaining("仅待开抢");
        authenticate(buyer.getId());
        purchaseService.purchase(id, new Requests.Purchase("buy-last", BigDecimal.ZERO, null));
        authenticate(buyer.getInviterId());
        assertThatThrownBy(() -> catalog.updateProduct(id, plan)).isInstanceOf(BusinessException.class).hasMessageContaining("仅待开抢");
        assertThat(catalog.get(id).saleStatus()).isEqualTo(SaleState.SOLD_OUT);
    }

    @Test
    void concurrentBuyersCannotOversellTheLastItem() throws Exception {
        UserAccount first = register("13942222222", "SNAPADMIN");
        UserAccount second = register("13943333333", "SNAPADMIN");
        Product product = product("Concurrency test item", 25, 1);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            var a = pool.submit(() -> attempt(first.getId(), product.getId(), ready, start));
            var b = pool.submit(() -> attempt(second.getId(), product.getId(), ready, start));
            ready.await(); start.countDown();
            assertThat(List.of(a.get(), b.get()).stream().filter(Boolean::booleanValue).count()).isEqualTo(1);
        } finally { pool.shutdownNow(); }
        assertThat(products.findById(product.getId()).orElseThrow().getRemainingQuantity()).isZero();
    }

    @Test
    void concurrentRetriesAndInvalidOrdersKeepRewardsAndReceiptsSeparate() throws Exception {
        UserAccount host = register("13947777770", "SNAPADMIN");
        UserAccount first = register("13947777771", host.getInviteCode());
        UserAccount second = register("13947777772", host.getInviteCode());
        Product product = product("Batch", 1200, 4);
        Coupon coupon = new Coupon(); coupon.setOwnerId(first.getId());
        coupon.setAmount(BigDecimal.valueOf(50)); coupons.save(coupon);
        var pool = Executors.newFixedThreadPool(12);
        var start = new CountDownLatch(1);
        try {
            var calls = IntStream.range(0, 12).mapToObj(i -> pool.submit(() -> {
                authenticate(i % 3 == 0 ? first.getId() : second.getId());
                try {
                    start.await();
                    return purchaseService.purchase(product.getId(), new Requests.Purchase(
                            "same-number", BigDecimal.ZERO, i % 3 == 1 ? null : coupon.getId())).inventoryId();
                } catch (BusinessException ex) {
                    assertThat(i % 3).isEqualTo(2);
                    assertThat(ex.getMessage()).containsAnyOf("优惠券不可用", "不同的商品或抵扣选项");
                    return "-1";
                } finally { SecurityContextHolder.clearContext(); }
            })).toList();
            start.countDown();
            for (int i = 0; i < calls.size(); i++) {
                String result = calls.get(i).get(10, TimeUnit.SECONDS);
                if (i % 3 == 2) assertThat(result).isEqualTo("-1");
                else assertThat(inventory.findByOwnerIdOrderByCreatedAtDesc(i % 3 == 0 ? first.getId() : second.getId()))
                        .singleElement().satisfies(item -> assertThat(item.getId()).isEqualTo(result));
            }
        } finally { pool.shutdownNow(); }
        assertThat(products.findById(product.getId()).orElseThrow().getRemainingQuantity()).isEqualTo(2);
        assertThat(users.findById(first.getId()).orElseThrow().getPoints()).isEqualByComparingTo("11500");
        assertThat(users.findById(second.getId()).orElseThrow().getPoints()).isEqualByComparingTo("12000");
        assertThat(users.findById(host.getId()).orElseThrow().getPoints()).isEqualByComparingTo("23.50");
    }

    @Test
    void simultaneousOrdersForDifferentProductsCanRedeemOneCouponOnlyOnce() throws Exception {
        UserAccount buyer = register("13947777773", "SNAPADMIN");
        Coupon coupon = new Coupon(); coupon.setOwnerId(buyer.getId());
        coupon.setAmount(BigDecimal.valueOf(50)); coupons.save(coupon);
        var items = List.of(product("A", 1200, 1), product("B", 1200, 1));
        var pool = Executors.newFixedThreadPool(2);
        var start = new CountDownLatch(1);
        try {
            var calls = items.stream().map(p -> pool.submit(() -> {
                authenticate(buyer.getId());
                try {
                    start.await();
                    purchaseService.purchase(p.getId(), new Requests.Purchase("coupon-" + p.getId(),
                            BigDecimal.ZERO, coupon.getId()));
                    return true;
                } catch (BusinessException ex) {
                    assertThat(ex.getMessage()).contains("优惠券不可用");
                    return false;
                } finally { SecurityContextHolder.clearContext(); }
            })).toList();
            start.countDown();
            assertThat(calls.get(0).get(10, TimeUnit.SECONDS)).isNotEqualTo(calls.get(1).get(10, TimeUnit.SECONDS));
        } finally { pool.shutdownNow(); }
        assertThat(inventory.findByOwnerIdOrderByCreatedAtDesc(buyer.getId())).hasSize(1);
        assertThat(users.findById(buyer.getId()).orElseThrow().getPoints()).isEqualByComparingTo("11500");
    }

    @Test
    void couponIsOnlyValidAboveOneThousandAndCannotOverDiscount() {
        UserAccount buyer = register("13944444444", "SNAPADMIN");
        Coupon coupon = new Coupon(); coupon.setOwnerId(buyer.getId()); coupon.setAmount(new BigDecimal("50")); coupons.save(coupon);
        Product boundary = product("Coupon boundary item", 1_000, 1);
        authenticate(buyer.getId());

        assertThatThrownBy(() -> purchaseService.purchase(boundary.getId(), new Requests.Purchase("coupon-boundary", BigDecimal.ZERO, coupon.getId())))
                .isInstanceOf(BusinessException.class).hasMessageContaining("超过 1000");
        assertThat(products.findById(boundary.getId()).orElseThrow().getRemainingQuantity()).isEqualTo(1);
        assertThat(coupons.findById(coupon.getId()).orElseThrow().isUsed()).isFalse();
    }

    @Test
    void saleStatusIsAppliedBeforePagination() {
        for (int i = 0; i < 7; i++) product("catalog-filter", 80, 1);
        Product scheduled = product("catalog-filter future", 80, 1);
        scheduled.setSaleStartAt(LocalDateTime.now().plusDays(1));
        products.save(scheduled);
        product("catalog-filter empty", 80, 0);
        var future = catalog.storefront(new Requests.CatalogFilter("catalog-filter", null, null, null, null, SaleState.SCHEDULED, 1));
        assertThat(future.totalElements()).isEqualTo(1);
        assertThat(future.items().get(0).id()).isEqualTo(scheduled.getId());
        var live = catalog.storefront(new Requests.CatalogFilter("catalog-filter", null, null, null, null, SaleState.ON_SALE, 2));
        assertThat(live.totalElements()).isEqualTo(7);
        assertThat(live.items()).hasSize(1);
        var sold = catalog.storefront(new Requests.CatalogFilter("catalog-filter", null, null, null, null, SaleState.SOLD_OUT, 1));
        assertThat(sold.items().get(0).name()).isEqualTo("catalog-filter empty");
    }

    @Test
    void listingRewardIsGrantedOnlyAfterFirstSaleAndNeverAgainAfterUnlist() {
        UserAccount buyer = register("13947776691", "SNAPADMIN");
        verifyListingRewardOnce("13947776692", buyer, RewardKind.COUPON);
        verifyListingRewardOnce("13947776693", buyer, RewardKind.POINTS);
    }

    private void verifyListingRewardOnce(String sellerPhone, UserAccount buyer, RewardKind rewardType) {
        UserAccount seller = register(sellerPhone, "SNAPADMIN");
        Product product = product("Reward sale " + rewardType, 20, 3);
        authenticate(seller.getId());
        String inventoryId = purchaseService.purchase(product.getId(),
                new Requests.Purchase("reward-source-" + rewardType, BigDecimal.ZERO, null, null, 3)).inventoryId();
        BigDecimal pointsBeforeListing = users.findById(seller.getId()).orElseThrow().getPoints();
        long couponsBeforeListing = coupons.findByOwnerIdOrderByCreatedAtDesc(seller.getId()).size();

        var firstListing = warehouseService.listInventory(inventoryId,
                new Requests.Listing(new BigDecimal("100"), rewardType, 3));
        assertThat(users.findById(seller.getId()).orElseThrow().getPoints()).isEqualByComparingTo(pointsBeforeListing);
        assertThat(coupons.findByOwnerIdOrderByCreatedAtDesc(seller.getId()).size())
                .isEqualTo(couponsBeforeListing);
        var ownedAgain = warehouseService.unlistInventory(firstListing.id());
        var relisted = warehouseService.listInventory(ownedAgain.id(),
                new Requests.Listing(new BigDecimal("100"), rewardType, 3));

        authenticate(buyer.getId());
        var bought = marketService.buyListing(relisted.id(), relisted.updatedAt(), BigDecimal.ONE);
        assertThat(bought.ownerId()).isEqualTo(buyer.getId());
        authenticate(seller.getId());
        if (RewardKind.POINTS.equals(rewardType)) {
            assertThat(users.findById(seller.getId()).orElseThrow().getPoints()).isEqualByComparingTo(pointsBeforeListing.add(new BigDecimal("10.00")));
            assertThat(pointsService.ledger()).filteredOn(row -> row.changeType().equals(PointKind.LISTING_SALE_REWARD)).hasSize(1);
        } else {
            assertThat(coupons.findByOwnerIdOrderByCreatedAtDesc(seller.getId()).size())
                    .isEqualTo(couponsBeforeListing + 1);
            assertThat(coupons.findByOwnerIdOrderByCreatedAtDesc(seller.getId())).filteredOn(c -> c.getSource().equals(CouponOrigin.LISTING_SALE_REWARD))
                    .singleElement().satisfies(coupon -> assertThat(coupon.getAmount()).isEqualByComparingTo("1.00"));
        }
        assertThat(noticeService.notices()).filteredOn(notice -> notice.title().equals("上架商品已售出"))
                .singleElement().satisfies(notice -> assertThat(notice.content()).contains("首次售出奖励已发放"));

        var returnedAfterSale = warehouseService.unlistInventory(relisted.id());
        RewardKind alternateReward = RewardKind.POINTS.equals(rewardType) ? RewardKind.COUPON : RewardKind.POINTS;
        relisted = warehouseService.listInventory(returnedAfterSale.id(),
                new Requests.Listing(new BigDecimal("100"), alternateReward, returnedAfterSale.quantity()));
        authenticate(buyer.getId());
        var remainder = marketService.marketplace(new Requests.CatalogFilter(product.getName(), null, null,
                null, null, SaleState.ON_SALE, 1)).items().get(0);
        marketService.buyListing(remainder.id(), remainder.updatedAt(), BigDecimal.ONE);
        authenticate(seller.getId());
        if (RewardKind.POINTS.equals(rewardType)) {
            assertThat(users.findById(seller.getId()).orElseThrow().getPoints()).isEqualByComparingTo(pointsBeforeListing.add(new BigDecimal("10.00")));
            assertThat(pointsService.ledger()).filteredOn(row -> row.changeType().equals(PointKind.LISTING_SALE_REWARD)).hasSize(1);
        } else {
            assertThat(coupons.findByOwnerIdOrderByCreatedAtDesc(seller.getId()).size())
                    .isEqualTo(couponsBeforeListing + 1);
        }
    }

    @Test
    void splitListingPreservesStockAndRejectsStaleConfirmation() {
        UserAccount seller = register("13947776661", "SNAPADMIN");
        UserAccount buyer = register("13947776662", "SNAPADMIN");
        authenticate(seller.getId());
        String id = purchaseService.purchase(product("Market test", 50, 1).getId(),
                new Requests.Purchase("market-split", BigDecimal.ZERO, null)).inventoryId();
        authenticate(seller.getInviterId());
        warehouseService.adjust(id, new Requests.InventoryAdjustment(5, null));
        String listingId = warehouseService.forceListing(id, true).id();
        assertThat(listingId).isNotEqualTo(id);
        var filter = new Requests.CatalogFilter("Market test", BigDecimal.TEN, BigDecimal.valueOf(50),
                LocalDateTime.now().minusHours(1), LocalDateTime.now(), SaleState.ON_SALE, 1);
        authenticate(seller.getId());
        assertThat(marketService.marketplace(filter).items()).isEmpty();
        authenticate(buyer.getId());
        var quote = marketService.marketplace(filter).items().get(0);
        for (String invalid : List.of("0", "-1", "1.5", "6", "4294967297")) {
            assertThatThrownBy(() -> marketService.buyListing(listingId, quote.updatedAt(), new BigDecimal(invalid)))
                    .isInstanceOf(BusinessException.class).hasMessageContaining("购买数量");
        }
        var bought = marketService.buyListing(listingId, quote.updatedAt(), BigDecimal.valueOf(2));
        assertThat(bought.quantity()).isEqualTo(2);
        assertThat(bought.ownerId()).isEqualTo(buyer.getId());
        assertThat(bought.status()).isEqualTo(StockState.OWNED);
        assertThat(bought.purchasePrice()).isEqualByComparingTo(quote.listingPrice());
        assertThatThrownBy(() -> marketService.buyListing(listingId, quote.updatedAt(), BigDecimal.ONE))
                .isInstanceOf(BusinessException.class).hasMessageContaining("已变化");
        var left = marketService.marketItem(listingId);
        assertThat(left.quantity()).isEqualTo(3);
        assertThat(left.ownerId()).isEqualTo(seller.getId());
        marketService.buyListing(listingId, left.updatedAt(), BigDecimal.valueOf(3));
        assertThat(marketService.marketplace(filter).items()).isEmpty();
        assertThat(warehouseService.warehouse()).extracting(i -> i.quantity()).containsExactlyInAnyOrder(2, 3);
    }

    private boolean attempt(String userId, String productId, CountDownLatch ready, CountDownLatch start) {
        authenticate(userId); ready.countDown();
        try {
            start.await();
            purchaseService.purchase(productId, new Requests.Purchase("concurrent-" + userId, BigDecimal.ZERO, null));
            return true;
        } catch (BusinessException ex) {
            return false;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return false;
        } finally { SecurityContextHolder.clearContext(); }
    }

    private UserAccount register(String phone, String inviterCode) {
        AuthDtos.AuthResult result = auth.register(new AuthDtos.RegisterRequest(phone, "123456", "secret1", "测试用户", inviterCode, null, null, null, null, null, null, null));
        return users.findById(result.user().id()).orElseThrow();
    }

    private Product product(String name, double price, int quantity) {
        Product product = new Product(); product.setName(name); product.setPrice(BigDecimal.valueOf(price));
        product.setTotalQuantity(quantity); product.setRemainingQuantity(quantity); product.setSaleStartAt(LocalDateTime.now().minusMinutes(1));
        return products.save(product);
    }

    @org.springframework.beans.factory.annotation.Autowired com.snapbuy.modules.system.service.PermissionService permissions;

    private void authenticate(String userId) {
        var access = permissions.resolve(userId);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(new com.snapbuy.core.secure.SnapBuyUser(userId, access.roles().contains("ADMIN") ? "ADMIN" : "USER", access), null,
                List.of(new SimpleGrantedAuthority("ROLE_USER"))));
    }
}
