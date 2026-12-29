package com.snapbuy.core.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class AdminAccess {
    private final String allowedIp;

    public AdminAccess(@Value("${app.admin-allowed-ip:}") String allowedIp) {
        this.allowedIp = allowedIp;
    }

    // Both Nginx listeners replace X-Real-IP. Only Nginx can reach the loopback backend remotely.
    public boolean allows(String role, String clientIp) {
        return !"ADMIN".equals(role) || allowedIp.isBlank()
                || allowedIp.equals(clientIp) || "127.0.0.1".equals(clientIp);
    }
}
