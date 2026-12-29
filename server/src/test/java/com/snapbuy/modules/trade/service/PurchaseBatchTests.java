package com.snapbuy.modules.trade.service;

import com.snapbuy.modules.auth.service.CurrentUserService;

import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.trade.service.impl.PurchaseServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PurchaseBatchTests {
    @Test
    void failedBatchIsSplitAndCallersOnlyReceiveCommittedResults() {
        var transaction = mock(PurchaseTransaction.class);
        var tasks = new ArrayDeque<Runnable>();
        var current = mock(CurrentUserService.class);
        when(current.currentId()).thenReturn("1", "2", "3", "4");
        PurchaseService service = new PurchaseServiceImpl(current, transaction, tasks::add);
        when(transaction.purchase(eq("1"), anyList())).thenAnswer(invocation -> {
            List<PurchaseService.Order> orders = invocation.getArgument(1);
            assertThat(orders).allMatch(order -> !order.reply().isDone());
            if (orders.stream().anyMatch(order -> "2".equals(order.buyerId())))
                throw new DataIntegrityViolationException("模拟单条写入失败");
            return orders.stream().map(order -> new PurchaseService.Result(
                    new Views.PurchaseView(order.buyerId(), "1", "测试商品", null, BigDecimal.ONE,
                            BigDecimal.ZERO, BigDecimal.ONE, BigDecimal.TEN, "成功"), null)).toList();
        });
        var request = new Requests.Purchase("same-id", BigDecimal.ZERO, null);
        var first = service.submitPurchase("1", request);
        var failed = service.submitPurchase("1", request);
        var last = service.submitPurchase("1", request);
        assertThat(tasks).hasSize(1);
        tasks.remove().run();
        assertThat(first.join().inventoryId()).isEqualTo("1");
        assertThatThrownBy(failed::join).hasCauseInstanceOf(DataIntegrityViolationException.class);
        assertThat(last.join().inventoryId()).isEqualTo("3");
        var next = service.submitPurchase("1", request);
        tasks.remove().run();
        assertThat(next.join().inventoryId()).isEqualTo("4");
    }
}
