package com.snapbuy.modules.operation.entity;

import com.snapbuy.core.persistence.AuditedEntity;

import com.snapbuy.core.Codes.AuditAction;
import com.baomidou.mybatisplus.annotation.*;

@TableName(value = "admin_operations")
public class AdminOperation extends AuditedEntity {
    @TableId(type = IdType.ASSIGN_ID) private String id;
    private String operatorId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS) private String targetId;
    public String getTargetId() { return targetId; }
    public void setTargetId(String targetId) { this.targetId = targetId; }
    private String operatorName;
    private AuditAction action;
    private int targetType;
    public int getTargetType() { return targetType; }
    public void setTargetType(int value) { targetType = value; }
    private String detail;
    public String getId() { return id; }
    public String getOperatorId() { return operatorId; }
    public void setOperatorId(String operatorId) { this.operatorId = operatorId; }
    public String getOperatorName() { return operatorName; }
    public void setOperatorName(String operatorName) { this.operatorName = operatorName; }
    public AuditAction getAction() { return action; }
    public void setAction(AuditAction action) { this.action = action; }
    public String getDetail() { return detail; }
    public void setDetail(String detail) { this.detail = detail; }
}
