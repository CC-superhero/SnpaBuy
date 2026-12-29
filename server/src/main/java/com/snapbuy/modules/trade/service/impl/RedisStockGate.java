package com.snapbuy.modules.trade.service.impl;

import com.snapbuy.core.Codes.*;

import com.snapbuy.modules.trade.service.StockGate;
import java.util.List;
import java.util.function.IntSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

@Service
public class RedisStockGate implements StockGate {
    private static final Logger log = LoggerFactory.getLogger(RedisStockGate.class);
    // 只缓存可售量。键过期只会触发重建，绝不释放数据库中的预占。
    private static final DefaultRedisScript<Long> DEBIT = new DefaultRedisScript<>("""
            local n = redis.call('GET', KEYS[1])
            if not n then
                if ARGV[2] == '' then return -1 end
                n = ARGV[2]
                redis.call('SET', KEYS[1], n, 'EX', 30)
            end
            if tonumber(n) < tonumber(ARGV[1]) then return 0 end
            redis.call('DECRBY', KEYS[1], ARGV[1])
            return 1
            """, Long.class);

    private final StringRedisTemplate redis;
    private final boolean enabled;
    private final String prefix;
    private volatile long retryAfter;

    public RedisStockGate(StringRedisTemplate redis, @Value("${snapbuy.redis.enabled:false}") boolean enabled,
                          @Value("${snapbuy.redis.prefix:snapbuy}") String prefix) {
        this.redis = redis;
        this.enabled = enabled;
        this.prefix = prefix;
    }

    private String key(OrderKind type, String target) { return prefix + ":stock:" + type + ":" + target; }

    @Override
    public Admission tryReserve(OrderKind type, String target, int quantity, IntSupplier available) {
        if (!enabled || System.currentTimeMillis() < retryAfter) return Admission.BYPASS;
        List<String> keys = List.of(key(type, target));
        String count = Integer.toString(quantity);
        Long result = debit(keys, count, "");
        if (Long.valueOf(-1).equals(result)) result = debit(keys, count, Integer.toString(available.getAsInt()));
        if (Long.valueOf(1).equals(result)) return Admission.DEBITED;
        if (Long.valueOf(0).equals(result)) {
            // 旧缓存、过期重建或其他请求回滚均可能导致少算，先做无锁核对。
            if (available.getAsInt() < quantity) return Admission.UNAVAILABLE;
            invalidate(type, target);
        }
        return Admission.BYPASS;
    }

    private Long debit(List<String> keys, String count, String seed) {
        try { return redis.execute(DEBIT, keys, count, seed); }
        catch (DataAccessException | IllegalStateException ex) { offline(ex); return null; }
    }

    @Override
    public void invalidate(OrderKind type, String target) {
        if (!enabled || System.currentTimeMillis() < retryAfter) return;
        try { redis.delete(key(type, target)); }
        catch (DataAccessException | IllegalStateException ex) { offline(ex); }
    }

    private void offline(Exception ex) {
        retryAfter = System.currentTimeMillis() + 5000;
        log.warn("Redis 库存预扣暂不可用，5 秒内使用数据库校验：{}", ex.getClass().getSimpleName());
    }
}
