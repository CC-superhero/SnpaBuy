package com.snapbuy.modules.warehouse.entity;

import com.snapbuy.core.persistence.AuditedEntity;

import com.snapbuy.core.Codes.*;

import com.baomidou.mybatisplus.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName(value = "inventory_items")
public class InventoryItem extends AuditedEntity {
    @TableId(type = IdType.ASSIGN_ID) private String id;
    @TableField(exist = false) private String productVersionId;
    public String getProductVersionId() { return productVersionId; }
    public void setProductVersionId(String id) { productVersionId = id; }
    private String batchId;
    private LocalDateTime receivedAt;
    public String getBatchId() { return batchId; }
    public void setBatchId(String id) { batchId = id; }
    public LocalDateTime getReceivedAt() { return receivedAt; }
    public void setReceivedAt(LocalDateTime time) { receivedAt = time; }
    private String ownerId;
    @TableField(exist = false) private String orderId;
    @TableField(exist = false) private Origin sourceType;
    @TableField(exist = false) private String productId;
    @TableField(exist = false) private String productName;
    @TableField(exist = false) private String imageUrl;
    @TableField(exist = false) private BigDecimal purchasePrice;
    @TableField(updateStrategy = FieldStrategy.ALWAYS) private BigDecimal listingPrice;
    private int quantity = 1;
    private StockState status = StockState.OWNED;
    private boolean online = true;
    @TableField(updateStrategy = FieldStrategy.ALWAYS) private RewardKind listingRewardType;
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private boolean listingRewardGranted;
    @TableField(updateStrategy = FieldStrategy.ALWAYS) private LocalDateTime listedAt;

    public void setId(String id) { this.id = id; }
    public String getId() { return id; }
    public String getOwnerId() { return ownerId; }
    public void setOwnerId(String ownerId) { this.ownerId = ownerId; }
    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    public Origin getSourceType() { return sourceType; }
    public void setSourceType(Origin sourceType) { this.sourceType = sourceType; }
    public String getProductId() { return productId; }
    public void setProductId(String productId) { this.productId = productId; }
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
    public StockState getStatus() { return status; }
    public void setStatus(StockState status) { this.status = status; }
    public boolean isOnline() { return online; }
    public void setOnline(boolean online) { this.online = online; }
    public RewardKind getListingRewardType() { return listingRewardType; }
    public void setListingRewardType(RewardKind listingRewardType) { this.listingRewardType = listingRewardType; }
    public boolean isListingRewardGranted() { return listingRewardGranted; }
    public void setListingRewardGranted(boolean listingRewardGranted) { this.listingRewardGranted = listingRewardGranted; }
    public LocalDateTime getListedAt() { return listedAt; }
    public void setListedAt(LocalDateTime listedAt) { this.listedAt = listedAt; }
    public void markUpdated() { updatedAt = LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS); }
}
