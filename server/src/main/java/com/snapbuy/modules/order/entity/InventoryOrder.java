package com.snapbuy.modules.order.entity;

import com.snapbuy.core.persistence.AuditedEntity;

import com.snapbuy.core.Codes.*;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;

@TableName("inventory_orders")
public class InventoryOrder extends AuditedEntity {
    @TableId(type = IdType.INPUT) private String id;
    @TableField(exist = false) private OrderKind orderType;
    private String tradeId;
    public String getTradeId() { return tradeId; }
    public void setTradeId(String id) { tradeId = id; }
    private String paymentId;
    public String getPaymentId() { return paymentId; }
    public void setPaymentId(String paymentId) { this.paymentId = paymentId; }
    private String buyerId;
    @TableField(exist = false) private String sellerId;
    @TableField(exist = false) private String inventoryId;
    @TableField(exist = false) private String productId;
    @TableField(exist = false) private String productName;
    @TableField(exist = false) private String imageUrl;
    private int quantity;
    @TableField(exist = false) private BigDecimal amount;
    @TableField(exist = false) private BigDecimal pointsDiscount = BigDecimal.ZERO;
    @TableField(exist = false) private BigDecimal couponDiscount = BigDecimal.ZERO;
    private BigDecimal simulatedPaid;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public OrderKind getOrderType() { return orderType; }
    public void setOrderType(OrderKind orderType) { this.orderType = orderType; }
    public String getBuyerId() { return buyerId; }
    public void setBuyerId(String buyerId) { this.buyerId = buyerId; }
    public String getSellerId() { return sellerId; }
    public void setSellerId(String sellerId) { this.sellerId = sellerId; }
    public String getInventoryId() { return inventoryId; }
    public void setInventoryId(String inventoryId) { this.inventoryId = inventoryId; }
    public String getProductId() { return productId; }
    public void setProductId(String productId) { this.productId = productId; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public BigDecimal getPointsDiscount() { return pointsDiscount; }
    public void setPointsDiscount(BigDecimal pointsDiscount) { this.pointsDiscount = pointsDiscount; }
    public BigDecimal getCouponDiscount() { return couponDiscount; }
    public void setCouponDiscount(BigDecimal couponDiscount) { this.couponDiscount = couponDiscount; }
    public BigDecimal getSimulatedPaid() { return simulatedPaid; }
    public void setSimulatedPaid(BigDecimal simulatedPaid) { this.simulatedPaid = simulatedPaid; }
}
