package com.snapbuy.modules.auth.entity;

import com.snapbuy.core.persistence.AuditedEntity;

import com.baomidou.mybatisplus.annotation.*;

@TableName("auth_login_log")
public class LoginLog extends AuditedEntity {
    @TableId(type = IdType.ASSIGN_ID) public String id;
    public String traceId;
    public String userId;
    public String accountMask;
    public int event;
    public int result;
    public String reasonCode;
    public String ip;
}
