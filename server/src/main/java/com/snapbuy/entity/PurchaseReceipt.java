package com.snapbuy.entity;

import com.baomidou.mybatisplus.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName(value = "purchase_receipts")
public class PurchaseReceipt {
    @TableId(type = IdType.AUTO) private Long id;
    private Long buyerId;
    private String requestId;
    private Long productId;
    private Long inventoryId;
    private BigDecimal paidAmount;
    private BigDecimal pointsToUse = BigDecimal.ZERO;
    @TableField(updateStrategy = FieldStrategy.ALWAYS) private Long couponId;
    @TableField(exist = false) private int quantity = 1;
    @TableField(exist = false) private Long orderId;
    @TableField(exist = false) private BigDecimal couponDiscount = BigDecimal.ZERO;
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getBuyerId() { return buyerId; }
    public void setBuyerId(Long buyerId) { this.buyerId = buyerId; }
    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Long getInventoryId() { return inventoryId; }
    public void setInventoryId(Long inventoryId) { this.inventoryId = inventoryId; }
    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }
    public BigDecimal getPointsToUse() { return pointsToUse; }
    public void setPointsToUse(BigDecimal pointsToUse) { this.pointsToUse = pointsToUse; }
    public Long getCouponId() { return couponId; }
    public void setCouponId(Long couponId) { this.couponId = couponId; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public BigDecimal getCouponDiscount() { return couponDiscount; }
    public void setCouponDiscount(BigDecimal couponDiscount) { this.couponDiscount = couponDiscount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
