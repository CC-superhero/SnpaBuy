package com.snapbuy.modules.trade.mapper;

import com.snapbuy.core.persistence.EntityRepository;

import com.snapbuy.core.Codes.*;

import com.snapbuy.modules.trade.entity.PaymentReservation;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PaymentRepository extends EntityRepository<PaymentReservation> {
    int reserveTrade(PaymentReservation row);
    PaymentReservation details(String id);
    int releaseSlot(String tradeId, String actor);
    String paidOrderId(@Param("id") String id);
    PaymentReservation byRequest(@Param("buyer") String buyer, @Param("request") String request);
    String lockPaymentId(@Param("id") String id);
    default PaymentReservation lock(String id) {
        // 只锁支付行，再读取关联信息。卖家和库存由结算服务按统一顺序加锁。
        return lockPaymentId(id) == null ? null : details(id);
    }
    boolean hasPending(@Param("type") OrderKind type, @Param("target") String target);
    boolean active(@Param("buyer") String buyer, @Param("type") OrderKind type, @Param("target") String target);
    List<PaymentReservation> flashConflicts(@Param("target") String target,
            @Param("buyers") List<String> buyers, @Param("keys") List<PurchaseBatchRepository.Key> keys);
    List<PaymentReservation> pending(@Param("buyer") String buyer);
    List<String> expired(@Param("now") LocalDateTime now);
    int finish(@Param("id") String id, @Param("status") PayState status, @Param("actor") String actor, @Param("now") LocalDateTime now);
}
