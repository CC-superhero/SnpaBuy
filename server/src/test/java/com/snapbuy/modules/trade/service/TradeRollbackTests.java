package com.snapbuy.modules.trade.service;

import com.snapbuy.modules.auth.service.AuthService;
import com.snapbuy.modules.benefit.service.PointsService;
import com.snapbuy.modules.notice.service.NoticeService;
import com.snapbuy.modules.order.service.OrderService;
import com.snapbuy.modules.warehouse.service.WarehouseService;

import com.snapbuy.core.Codes.*;

import com.snapbuy.modules.auth.dto.AuthDtos;
import com.snapbuy.common.dto.Requests;
import com.snapbuy.modules.product.entity.Product;
import com.snapbuy.modules.product.mapper.ProductRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:tradeRollback;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "snapbuy.data-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
})
class TradeRollbackTests {
    @Autowired AuthService auth;
    @Autowired OrderService orders;
    @Autowired WarehouseService warehouse;
    @Autowired MarketService market;
    @Autowired PointsService points;
    @Autowired PurchaseService purchases;
    @Autowired PaymentService payments;
    @Autowired ProductRepository products;
    @SpyBean NoticeService notices;

    @AfterEach
    void clearUser() { SecurityContextHolder.clearContext(); }

    @Test
    void failedSettlementLeavesOnlyTheOriginalHoldForRetry() {
        login(register("13941121004"));
        Product product = createProduct();
        var hold = payments.reserve(new PaymentService.Reserve("payment-rollback", OrderKind.FLASH_SALE, product.getId(),
                BigDecimal.ONE, product.getPrice(), null, null, null));
        doThrow(new DataIntegrityViolationException("模拟发信失败")).doCallRealMethod()
                .when(notices).purchased(any(), any());
        assertThatThrownBy(() -> payments.pay(hold.id())).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(payments.pending()).extracting(PaymentService.Payment::id).containsExactly(hold.id());
        assertThat(products.selectById(product.getId()).getRemainingQuantity()).isZero();
        assertThat(orders.orders(null).items()).isEmpty();
        assertThat(warehouse.warehouse()).isEmpty();
        assertThat(points.ledger()).isEmpty();
        assertThat(payments.pay(hold.id()).status()).isEqualTo(PayState.PAID);
        assertThat(orders.orders(null).items()).hasSize(1);
        assertThat(warehouse.warehouse()).hasSize(1);
        assertThat(points.ledger()).hasSize(1);
    }

    @Test
    void failedPurchaseNoticeRollsBackStockOrderAndReceiptBeforeRetry() {
        login(register("13941121001"));
        Product product = createProduct();
        var request = new Requests.Purchase("rollback-retry", BigDecimal.ZERO, null);
        doThrow(new DataIntegrityViolationException("模拟抢购通知失败")).doCallRealMethod()
                .when(notices).purchased(any(), any());
        assertThatThrownBy(() -> purchases.purchase(product.getId(), request))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(products.findById(product.getId()).orElseThrow().getRemainingQuantity()).isOne();
        assertThat(orders.orders(null).items()).isEmpty();
        assertThat(warehouse.warehouse()).isEmpty();
        assertThat(points.ledger()).isEmpty();
        assertThat(notices.notices()).isEmpty();
        purchases.purchase(product.getId(), request);
        assertThat(orders.orders(null).items()).hasSize(1);
        assertThat(warehouse.warehouse()).hasSize(1);
        assertThat(notices.notices()).hasSize(1);
    }

    @Test
    void failedMarketNoticeRollsBackTransferAndFirstReward() {
        String seller = register("13941121002");
        String buyer = register("13941121003");
        login(seller);
        String id = purchases.purchase(createProduct().getId(),
                new Requests.Purchase("rollback-market", BigDecimal.ZERO, null)).inventoryId();
        String listing = warehouse.listInventory(id, new Requests.Listing(BigDecimal.TEN, RewardKind.POINTS)).id();
        var previous = points.ledger();
        login(buyer);
        var quote = market.marketItem(listing);
        doThrow(new DataIntegrityViolationException("模拟闲置通知失败")).doCallRealMethod()
                .when(notices).sold(any(), any(), any());
        assertThatThrownBy(() -> market.buyListing(listing, quote.updatedAt(), BigDecimal.ONE))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(orders.orders(null).items()).isEmpty();
        assertThat(warehouse.warehouse()).isEmpty();
        assertThat(notices.notices()).isEmpty();
        login(seller);
        assertThat(points.ledger()).isEqualTo(previous);
        assertThat(warehouse.warehouse()).singleElement().satisfies(item -> assertThat(item.status()).isEqualTo(StockState.LISTED));
        login(buyer);
        market.buyListing(listing, quote.updatedAt(), BigDecimal.ONE);
        login(seller);
        assertThat(points.ledger()).filteredOn(e -> e.changeType().equals(PointKind.LISTING_SALE_REWARD)).hasSize(1);
    }

    private Product createProduct() {
        Product product = new Product();
        product.setName("事务回滚验证");
        product.setPrice(BigDecimal.TEN);
        product.setTotalQuantity(1);
        product.setRemainingQuantity(1);
        product.setSaleStartAt(LocalDateTime.now().minusMinutes(1));
        return products.save(product);
    }

    private String register(String phone) {
        return auth.register(new AuthDtos.RegisterRequest(phone, "123456", "secret1", "交易测试",
                "SNAPADMIN", null, null, null, null, null, null, null)).user().id();
    }

    private void login(String id) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(new com.snapbuy.core.secure.SnapBuyUser(id, "USER"), null, List.of()));
    }
}
