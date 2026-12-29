package com.snapbuy.modules.notice.entity;

import com.snapbuy.core.persistence.AuditedEntity;

import com.baomidou.mybatisplus.annotation.*;

@TableName(value = "notices", autoResultMap = true)
public class Notice extends AuditedEntity {
    @TableId(type = IdType.ASSIGN_ID) private String id;
    private String ownerId;
    private String title;
    private String content;
    @TableField("read_flag") private boolean read;

    public void setId(String id) { this.id = id; }
    public String getId() { return id; }
    public String getOwnerId() { return ownerId; }
    public void setOwnerId(String ownerId) { this.ownerId = ownerId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }
}
