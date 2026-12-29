package com.snapbuy.modules.product.entity;

import com.snapbuy.core.persistence.AuditedEntity;

import com.baomidou.mybatisplus.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName(value = "products")
public class Product extends AuditedEntity {
    @TableId(type = IdType.ASSIGN_ID) private String id;
    private String currentVersionId;
    public String getCurrentVersionId() { return currentVersionId; }
    public void setCurrentVersionId(String id) { this.currentVersionId = id; }

    @TableField(exist = false) private String name;
    @TableField(exist = false) private String imageUrl;
    @TableField(exist = false) private String description;
    @TableField(exist = false) private BigDecimal price;
    private int totalQuantity;
    private int remainingQuantity;
    private LocalDateTime saleStartAt;
    private boolean online = true;

    public void setId(String id) { this.id = id; }
    public String getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public int getTotalQuantity() { return totalQuantity; }
    public void setTotalQuantity(int totalQuantity) { this.totalQuantity = totalQuantity; }
    public int getRemainingQuantity() { return remainingQuantity; }
    public void setRemainingQuantity(int remainingQuantity) { this.remainingQuantity = remainingQuantity; }
    public LocalDateTime getSaleStartAt() { return saleStartAt; }
    public void setSaleStartAt(LocalDateTime saleStartAt) { this.saleStartAt = saleStartAt; }
    public boolean isOnline() { return online; }
    public void setOnline(boolean online) { this.online = online; }
}
