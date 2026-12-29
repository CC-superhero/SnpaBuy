package com.snapbuy.modules.trade.entity;

import com.snapbuy.core.persistence.AuditedEntity;

import com.snapbuy.core.Codes.*;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("payment_reservations")
public class PaymentReservation extends AuditedEntity {
    @TableId(type = IdType.INPUT)
    public String id;
    @TableField(exist = false) public String buyerId;
    @TableField(exist = false) public String requestId;
    @TableField(exist = false) public OrderKind orderType;
    @TableField(exist = false) public String targetId;
    @TableField(exist = false) public LocalDateTime expectedUpdatedAt;
    @TableField(exist = false) public String sellerId;
    @TableField(exist = false) public String sellerName;
    @TableField(exist = false) public String productName;
    @TableField(exist = false) public String imageUrl;
    @TableField(exist = false) public int quantity;
    @TableField(exist = false) public BigDecimal amount;
    @TableField(exist = false) public BigDecimal pointsHeld = BigDecimal.ZERO;
    @TableField(exist = false) public String couponId;
    @TableField(exist = false) public BigDecimal couponDiscount = BigDecimal.ZERO;
    @TableField(exist = false) public BigDecimal payable;
    public PayState status = PayState.PENDING;
    public String tradeId;
    @TableField(exist = false) public String productVersionId;
    @TableField(exist = false) public BigDecimal unitPrice;
    public LocalDateTime expiresAt;
    public LocalDateTime finishedAt;

    public boolean market() { return OrderKind.MARKETPLACE.equals(orderType); }
}
