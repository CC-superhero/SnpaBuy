package com.snapbuy.modules.system.entity;

import com.snapbuy.core.persistence.AuditedEntity;

import com.baomidou.mybatisplus.annotation.*;

@TableName("sys_role_menu")
public class RoleMenu extends AuditedEntity {
    @TableId(type = IdType.ASSIGN_ID) public String id;
    public String roleId;
    public String menuId;
}
