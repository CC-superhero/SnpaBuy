package com.snapbuy.entity;

import com.baomidou.mybatisplus.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName(value = "user_accounts", autoResultMap = true)
public class UserAccount {
    @TableId(type = IdType.AUTO) private Long id;
    private String phone;
    private String passwordHash;
    private String nickname;
    private String inviteCode;
    @TableField(updateStrategy = FieldStrategy.ALWAYS) private Long inviterId;
    private String role = "USER";
    private boolean banned;
    private boolean deleted;
    private BigDecimal points = BigDecimal.ZERO;
    @TableField(typeHandler = SensitiveDataHandler.class, updateStrategy = FieldStrategy.ALWAYS) private String fullName;
    @TableField(typeHandler = SensitiveDataHandler.class, updateStrategy = FieldStrategy.ALWAYS) private String address;
    @TableField(typeHandler = SensitiveDataHandler.class, updateStrategy = FieldStrategy.ALWAYS) private String bankCard;
    @TableField(typeHandler = SensitiveDataHandler.class, updateStrategy = FieldStrategy.ALWAYS) private String wechatCode;
    @TableField(typeHandler = SensitiveDataHandler.class, updateStrategy = FieldStrategy.ALWAYS) private String alipayCode;
    @TableField(typeHandler = SensitiveDataHandler.class, updateStrategy = FieldStrategy.ALWAYS) private String avatarUrl;
    @TableField(typeHandler = SensitiveDataHandler.class, updateStrategy = FieldStrategy.ALWAYS) private String idCard;
    private LocalDateTime createdAt = LocalDateTime.now();

    public UserAccount() { }

    public UserAccount(Long id, Long inviterId, BigDecimal points, boolean banned, boolean deleted) {
        this.id = id; this.inviterId = inviterId; this.points = points;
        this.banned = banned; this.deleted = deleted;
    }

    public Long getId() { return id; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public String getInviteCode() { return inviteCode; }
    public void setInviteCode(String inviteCode) { this.inviteCode = inviteCode; }
    public Long getInviterId() { return inviterId; }
    public void setInviterId(Long inviterId) { this.inviterId = inviterId; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public boolean isBanned() { return banned; }
    public void setBanned(boolean banned) { this.banned = banned; }
    public boolean isDeleted() { return deleted; }
    public void setDeleted(boolean deleted) { this.deleted = deleted; }
    public BigDecimal getPoints() { return points; }
    public void setPoints(BigDecimal points) { this.points = points; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getBankCard() { return bankCard; }
    public void setBankCard(String bankCard) { this.bankCard = bankCard; }
    public String getWechatCode() { return wechatCode; }
    public void setWechatCode(String wechatCode) { this.wechatCode = wechatCode; }
    public String getAlipayCode() { return alipayCode; }
    public void setAlipayCode(String alipayCode) { this.alipayCode = alipayCode; }
    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }
    public String getIdCard() { return idCard; }
    public void setIdCard(String idCard) { this.idCard = idCard; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
