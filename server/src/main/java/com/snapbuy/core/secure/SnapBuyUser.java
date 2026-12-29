package com.snapbuy.core.secure;

public record SnapBuyUser(String userId, String role, com.snapbuy.modules.auth.dto.AuthDtos.Access access) implements java.security.Principal {
    public SnapBuyUser(String id, String role) { this(id, role, null); }
    @Override public String getName() { return userId; }
    public String getUserId() { return userId; }
}
