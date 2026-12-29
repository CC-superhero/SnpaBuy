package com.snapbuy.core.secure.utils;

import com.snapbuy.core.secure.SnapBuyUser;
import org.springframework.security.core.context.SecurityContextHolder;

public final class SecureUtil {
    private SecureUtil() {}

    public static SnapBuyUser getUser() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof SnapBuyUser user ? user : null;
    }

    public static boolean permitted(String code) {
        var principal = getUser();
        return principal != null && principal.access() != null && principal.access().permissions().contains(code);
    }

    public static String contact(String phone) {
        return phone == null || permitted("contact:read") ? phone : phone.replaceAll("^(.{3}).*(.{4})$", "$1****$2");
    }

    public static String getUserId() {
        var user = getUser();
        return user == null ? null : user.getUserId();
    }
}
