package com.snapbuy.modules.benefit.entity;

import com.snapbuy.core.persistence.AuditedEntity;

import com.snapbuy.core.Codes.*;

import com.baomidou.mybatisplus.annotation.*;
import java.math.BigDecimal;

@TableName(value = "points_ledger")
public class PointsLedger extends AuditedEntity {
    @TableId(type = IdType.ASSIGN_ID) private String id;
    private String ownerId;
    private BigDecimal changeAmount;
    private PointKind changeType;
    @TableField(updateStrategy = FieldStrategy.ALWAYS) private String memo;

    public void setId(String id) { this.id = id; }
    public String getId() { return id; }
    public String getOwnerId() { return ownerId; }
    public void setOwnerId(String ownerId) { this.ownerId = ownerId; }
    public BigDecimal getChangeAmount() { return changeAmount; }
    public void setChangeAmount(BigDecimal changeAmount) { this.changeAmount = changeAmount; }
    public PointKind getChangeType() { return changeType; }
    public void setChangeType(PointKind changeType) { this.changeType = changeType; }
    public String getMemo() { return memo; }
    public void setMemo(String memo) { this.memo = memo; }
}
