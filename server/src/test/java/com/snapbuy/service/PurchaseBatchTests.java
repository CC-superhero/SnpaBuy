package com.snapbuy.service;

import com.snapbuy.dto.Requests;
import com.snapbuy.dto.Views;
import com.snapbuy.service.impl.PurchaseServiceImpl;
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
        when(current.currentId()).thenReturn(1L, 2L, 3L, 4L);
        PurchaseService service = new PurchaseServiceImpl(current, transaction, tasks::add);
        when(transaction.purchase(eq(1L), anyList())).thenAnswer(invocation -> {
            List<PurchaseService.Order> orders = invocation.getArgument(1);
            assertThat(orders).allMatch(order -> !order.reply().isDone());
            if (orders.stream().anyMatch(order -> order.buyerId() == 2L))
                throw new DataIntegrityViolationException("模拟单条写入失败");
            return orders.stream().map(order -> new PurchaseService.Result(
                    new Views.PurchaseView(order.buyerId(), 1L, "测试商品", null, BigDecimal.ONE,
                            BigDecimal.ZERO, BigDecimal.ONE, BigDecimal.TEN, "成功"), null)).toList();
        });
        var request = new Requests.Purchase("same-id", BigDecimal.ZERO, null);
        var first = service.submitPurchase(1L, request);
        var failed = service.submitPurchase(1L, request);
        var last = service.submitPurchase(1L, request);
        assertThat(tasks).hasSize(1);
        tasks.remove().run();
        assertThat(first.join().inventoryId()).isEqualTo(1L);
        assertThatThrownBy(failed::join).hasCauseInstanceOf(DataIntegrityViolationException.class);
        assertThat(last.join().inventoryId()).isEqualTo(3L);
        var next = service.submitPurchase(1L, request);
        tasks.remove().run();
        assertThat(next.join().inventoryId()).isEqualTo(4L);
    }
}
