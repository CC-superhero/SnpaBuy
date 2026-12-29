package com.snapbuy.modules.log.entity;

import com.snapbuy.core.persistence.AuditedEntity;

import com.baomidou.mybatisplus.annotation.*;

public abstract class DiagnosticEvent extends AuditedEntity {
    @TableId(type = IdType.ASSIGN_ID) public String id;
    public String eventId;
    public String traceId;
    public String actorId;
    public String environment;
}
