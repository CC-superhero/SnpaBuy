package com.snapbuy.modules.system.entity;

import com.snapbuy.core.persistence.AuditedEntity;
import com.snapbuy.core.persistence.SensitiveDataHandler;

import com.baomidou.mybatisplus.annotation.*;
import com.snapbuy.core.Codes.AccountState;
import java.math.BigDecimal;

@TableName(value = "user_accounts", autoResultMap = true)
public class UserAccount extends AuditedEntity {
    @TableId(type = IdType.ASSIGN_ID) private String id;
    private String phone;
    private String passwordHash;
    private String nickname;
    private String inviteCode;
    @TableField(updateStrategy = FieldStrategy.ALWAYS) private String inviterId;
    @TableField(exist = false) private String role = "USER";
    private AccountState status = AccountState.ACTIVE;
    private BigDecimal points = BigDecimal.ZERO;
    @TableField(typeHandler = SensitiveDataHandler.class, updateStrategy = FieldStrategy.ALWAYS) private String fullName;
    @TableField(typeHandler = SensitiveDataHandler.class, updateStrategy = FieldStrategy.ALWAYS) private String address;
    @TableField(typeHandler = SensitiveDataHandler.class, updateStrategy = FieldStrategy.ALWAYS) private String bankCard;
    @TableField(typeHandler = SensitiveDataHandler.class, updateStrategy = FieldStrategy.ALWAYS) private String wechatCode;
    @TableField(typeHandler = SensitiveDataHandler.class, updateStrategy = FieldStrategy.ALWAYS) private String alipayCode;
    @TableField(typeHandler = SensitiveDataHandler.class, updateStrategy = FieldStrategy.ALWAYS) private String avatarUrl;
    @TableField(typeHandler = SensitiveDataHandler.class, updateStrategy = FieldStrategy.ALWAYS) private String idCard;

    public UserAccount() { }

    public UserAccount(String id, String inviterId, BigDecimal points, boolean banned, boolean deleted) {
        this.id = id; this.inviterId = inviterId; this.points = points;
        setBanned(banned); if (deleted) setDeleted(true);
    }

    public void setId(String id) { this.id = id; }
    public String getId() { return id; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public String getInviteCode() { return inviteCode; }
    public void setInviteCode(String inviteCode) { this.inviteCode = inviteCode; }
    public String getInviterId() { return inviterId; }
    public void setInviterId(String inviterId) { this.inviterId = inviterId; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public boolean isBanned() { return status == AccountState.BANNED; }
    public void setBanned(boolean banned) { status = banned ? AccountState.BANNED : AccountState.ACTIVE; }
    public boolean isDeleted() { return status == AccountState.DELETED; }
    public void setDeleted(boolean deleted) { status = deleted ? AccountState.DELETED : AccountState.ACTIVE; }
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
}
