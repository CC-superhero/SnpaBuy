package com.snapbuy.entity;

import com.baomidou.mybatisplus.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName(value = "inventory_items")
public class InventoryItem {
    @TableId(type = IdType.AUTO) private Long id;
    private Long ownerId;
    private Long orderId;
    private String sourceType;
    @TableField(updateStrategy = FieldStrategy.ALWAYS) private Long productId;
    private String productName;
    @TableField(updateStrategy = FieldStrategy.ALWAYS) private String imageUrl;
    private BigDecimal purchasePrice;
    @TableField(updateStrategy = FieldStrategy.ALWAYS) private BigDecimal listingPrice;
    private int quantity = 1;
    private String status = "OWNED";
    private boolean online = true;
    private String listingRewardType;
    private boolean listingRewardGranted;
    private LocalDateTime createdAt = LocalDateTime.now();
    @TableField(updateStrategy = FieldStrategy.ALWAYS) private LocalDateTime listedAt;
    @TableField(updateStrategy = FieldStrategy.ALWAYS) private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public Long getOwnerId() { return ownerId; }
    public void setOwnerId(Long ownerId) { this.ownerId = ownerId; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public BigDecimal getPurchasePrice() { return purchasePrice; }
    public void setPurchasePrice(BigDecimal purchasePrice) { this.purchasePrice = purchasePrice; }
    public BigDecimal getListingPrice() { return listingPrice; }
    public void setListingPrice(BigDecimal listingPrice) { this.listingPrice = listingPrice; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public boolean isOnline() { return online; }
    public void setOnline(boolean online) { this.online = online; }
    public String getListingRewardType() { return listingRewardType; }
    public void setListingRewardType(String listingRewardType) { this.listingRewardType = listingRewardType; }
    public boolean isListingRewardGranted() { return listingRewardGranted; }
    public void setListingRewardGranted(boolean listingRewardGranted) { this.listingRewardGranted = listingRewardGranted; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getListedAt() { return listedAt; }
    public void setListedAt(LocalDateTime listedAt) { this.listedAt = listedAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt == null ? createdAt : updatedAt; }
    public void markUpdated() { updatedAt = LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS); }
}
