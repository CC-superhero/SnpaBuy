package com.snapbuy.modules.system.entity;

import com.snapbuy.core.persistence.AuditedEntity;

import com.baomidou.mybatisplus.annotation.*;

@TableName("sys_menu")
public class SysMenu extends AuditedEntity {
    @TableId(type = IdType.ASSIGN_ID) public String id;
    @TableField(updateStrategy = FieldStrategy.ALWAYS) public String parentId;
    public int side;
    public int kind;
    public String code;
    public String name;
    @TableField(updateStrategy = FieldStrategy.ALWAYS) public String routeKey;
    public String menuAlias;
    public String remark;
    public String icon;
    public int sort;
    public boolean visible;
    public boolean enabled;
    public int version;
}
