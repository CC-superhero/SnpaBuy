package com.snapbuy.modules.auth.entity;

import com.snapbuy.core.persistence.AuditedEntity;

import com.baomidou.mybatisplus.annotation.*;
import java.time.LocalDateTime;

@TableName("auth_session")
public class AuthSession extends AuditedEntity {
    @TableId(type = IdType.ASSIGN_ID) public String id;
    public String userId;
    public String accessDigest;
    public String refreshDigest;
    public LocalDateTime accessExpiresAt;
    public LocalDateTime refreshExpiresAt;
    public LocalDateTime revokedAt;
    public int revision;
}
