package com.snapbuy.modules.order.entity;

import com.snapbuy.core.persistence.AuditedEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class PurchaseReceipt extends AuditedEntity {
    private String id;
    private LocalDateTime receivedAt;
    public LocalDateTime getReceivedAt() { return receivedAt; }
    public void setReceivedAt(LocalDateTime value) { receivedAt = value; }
    private String batchId;
    public void setBatchId(String id) { batchId = id; }
    public String getBatchId() { return batchId; }
    private String paymentId;
    public String getPaymentId() { return paymentId; }
    public void setPaymentId(String paymentId) { this.paymentId = paymentId; }
    private String buyerId;
    private String requestId;
    private String productId;
    private String inventoryId;
    private BigDecimal paidAmount;
    private BigDecimal pointsToUse = BigDecimal.ZERO;
    private String couponId;
    private int quantity = 1;
    private String orderId;
    private BigDecimal couponDiscount = BigDecimal.ZERO;

    public void setId(String id) { this.id = id; }
    public String getId() { return id; }
    public String getBuyerId() { return buyerId; }
    public void setBuyerId(String buyerId) { this.buyerId = buyerId; }
    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
    public String getProductId() { return productId; }
    public void setProductId(String productId) { this.productId = productId; }
    public String getInventoryId() { return inventoryId; }
    public void setInventoryId(String inventoryId) { this.inventoryId = inventoryId; }
    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }
    public BigDecimal getPointsToUse() { return pointsToUse; }
    public void setPointsToUse(BigDecimal pointsToUse) { this.pointsToUse = pointsToUse; }
    public String getCouponId() { return couponId; }
    public void setCouponId(String couponId) { this.couponId = couponId; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    public BigDecimal getCouponDiscount() { return couponDiscount; }
    public void setCouponDiscount(BigDecimal couponDiscount) { this.couponDiscount = couponDiscount; }
}
