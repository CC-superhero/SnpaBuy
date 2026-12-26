package com.snapbuy.entity;

import com.baomidou.mybatisplus.annotation.*;
import java.time.LocalDateTime;

@TableName(value = "admin_operations")
public class AdminOperation {
    @TableId(type = IdType.AUTO) private Long id;
    private Long operatorId;
    @TableField(updateStrategy = FieldStrategy.ALWAYS) private Long targetId;
    public Long getTargetId() { return targetId; }
    public void setTargetId(Long targetId) { this.targetId = targetId; }
    private String operatorName;
    private String action;
    private String detail;
    private LocalDateTime createdAt = LocalDateTime.now();
    public Long getId() { return id; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
    public String getOperatorName() { return operatorName; }
    public void setOperatorName(String operatorName) { this.operatorName = operatorName; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getDetail() { return detail; }
    public void setDetail(String detail) { this.detail = detail; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
