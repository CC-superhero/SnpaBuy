package com.snapbuy.modules.trade.service;

import com.snapbuy.core.Codes.*;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface PaymentService {
    record Reserve(@NotBlank @Size(max = 64) String requestId,
                   @NotNull OrderKind orderType,
                   @NotNull @com.snapbuy.common.RecordId String targetId, @NotNull @Positive @Max(Integer.MAX_VALUE) @Digits(integer = 10, fraction = 0) BigDecimal quantity,
                   @NotNull @Positive BigDecimal expectedPrice, LocalDateTime expectedUpdatedAt,
                   BigDecimal pointsToUse, @com.snapbuy.common.RecordId String couponId) {}

    record Payment(@JsonFormat(shape = JsonFormat.Shape.STRING) String id, OrderKind orderType, String targetId,
                   String productName, String imageUrl, String sellerName, int quantity, BigDecimal amount,
                   BigDecimal pointsDiscount, BigDecimal couponDiscount, BigDecimal payable,
                   PayState status, long expiresAt, long serverTime, BigDecimal pointsBalance, String orderId) {}

    record Lookup(@com.snapbuy.common.RecordId String id, @Size(max = 64) String requestId) {}
    Payment status(Lookup request);

    Payment reserve(Reserve request);
    List<Payment> pending();
    Payment pay(String id);
    Payment cancel(String id);
    void expireDue();
}
