package com.snapbuy.modules.system.entity;

import com.snapbuy.core.persistence.AuditedEntity;

import com.baomidou.mybatisplus.annotation.*;

@TableName("sys_user_role")
public class UserRole extends AuditedEntity {
    @TableId(type = IdType.ASSIGN_ID) public String id;
    public String userId;
    public String roleId;
}
