package com.snapbuy.modules.benefit.entity;

import com.snapbuy.core.persistence.AuditedEntity;

import com.snapbuy.core.Codes.*;

import com.baomidou.mybatisplus.annotation.*;
import java.math.BigDecimal;

@TableName(value = "coupons")
public class Coupon extends AuditedEntity {
    @TableId(type = IdType.ASSIGN_ID) private String id;
    private String ownerId;
    private BigDecimal amount;
    private boolean used;
    private CouponOrigin source = CouponOrigin.ADMIN;

    public String getId() { return id; }
    public String getOwnerId() { return ownerId; }
    public void setOwnerId(String ownerId) { this.ownerId = ownerId; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public boolean isUsed() { return used; }
    public void setUsed(boolean used) { this.used = used; }
    public CouponOrigin getSource() { return source; }
    public void setSource(CouponOrigin source) { this.source = source; }
}
