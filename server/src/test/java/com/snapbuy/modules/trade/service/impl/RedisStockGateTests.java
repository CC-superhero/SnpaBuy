package com.snapbuy.modules.trade.service.impl;

import com.snapbuy.core.Codes.*;

import com.snapbuy.modules.trade.service.StockGate.Admission;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RedisStockGateTests {
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final RedisStockGate gate = new RedisStockGate(redis, true, "test");
    private final List<String> keys = List.of("test:stock:FLASH_SALE:7");

    @Test
    void coldStartSeedsAvailableStockAndStaleZeroCannotHideReleasedStock() {
        when(redis.execute(anyScript(), eq(keys), eq("2"), eq(""))).thenReturn(-1L, 0L, 0L);
        when(redis.execute(anyScript(), eq(keys), eq("2"), eq("5"))).thenReturn(1L);
        assertThat(gate.tryReserve(OrderKind.FLASH_SALE, "7", 2, () -> 5)).isEqualTo(Admission.DEBITED);
        assertThat(gate.tryReserve(OrderKind.FLASH_SALE, "7", 2, () -> 0)).isEqualTo(Admission.UNAVAILABLE);
        assertThat(gate.tryReserve(OrderKind.FLASH_SALE, "7", 2, () -> 3)).isEqualTo(Admission.BYPASS);
        verify(redis).delete(keys.get(0));
    }

    @Test
    void connectionFailureSkipsFurtherRedisCallsDuringBackoff() {
        when(redis.execute(anyScript(), eq(keys), eq("1"), eq("")))
                .thenThrow(new RedisConnectionFailureException("offline"));
        assertThat(gate.tryReserve(OrderKind.FLASH_SALE, "7", 1, () -> 1)).isEqualTo(Admission.BYPASS);
        assertThat(gate.tryReserve(OrderKind.MARKETPLACE, "7", 1, () -> 1)).isEqualTo(Admission.BYPASS);
        gate.invalidate(OrderKind.FLASH_SALE, "7");
        verify(redis).execute(anyScript(), eq(keys), eq("1"), eq(""));
        verifyNoMoreInteractions(redis);
    }

    private RedisScript<Long> anyScript() { return any(); }
}
