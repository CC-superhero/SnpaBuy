package com.snapbuy.modules.system.entity;

import com.snapbuy.core.persistence.AuditedEntity;

import com.baomidou.mybatisplus.annotation.*;

@TableName("sys_role")
public class SysRole extends AuditedEntity {
    @TableId(type = IdType.ASSIGN_ID) public String id;
    public String code;
    public String name;
    public boolean builtin;
    public boolean userAccess;
    public boolean adminAccess;
    public boolean enabled;
    public int version;
}
