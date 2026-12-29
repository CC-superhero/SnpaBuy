package com.snapbuy.core.persistence;

import com.baomidou.mybatisplus.annotation.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.LocalDateTime;

public abstract class AuditedEntity {
    @JsonIgnore @TableLogic
    private Integer isDelete;
    @JsonIgnore @TableField(fill = FieldFill.INSERT, updateStrategy = FieldStrategy.NEVER)
    private String createdBy;
    @JsonIgnore @TableField(fill = FieldFill.INSERT_UPDATE, updateStrategy = FieldStrategy.ALWAYS)
    private String updatedBy;
    @TableField(fill = FieldFill.INSERT, updateStrategy = FieldStrategy.NEVER)
    public LocalDateTime createdAt = LocalDateTime.now();
    @TableField(fill = FieldFill.INSERT_UPDATE)
    protected LocalDateTime updatedAt;

    public String getCreatedBy() { return createdBy; }
    public String getUpdatedBy() { return updatedBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime time) { createdAt = time; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }

    public void onInsert(String actor, LocalDateTime time) {
        isDelete = 0;
        createdBy = actor;
        createdAt = time;
        onUpdate(actor, time);
    }

    public void onUpdate(String actor, LocalDateTime time) {
        updatedBy = actor;
        updatedAt = time;
    }
}
