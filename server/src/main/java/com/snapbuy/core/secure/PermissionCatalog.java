package com.snapbuy.core.secure;

import java.util.*;

public final class PermissionCatalog {
    private PermissionCatalog() {}
    public record Page(String route, String name, String path, String code, String parent) {}
    public static final String LOG_DIRECTORY = "log:menu";
    public static final String LOG_DIRECTORY_NAME = "日志";
    public static final List<Page> PAGES = List.of(
            new Page("Dashboard", "运营概览", "/admin", "dashboard:read", null),
            new Page("AdminProduct", "商品列表", "/admin/products", "product:read", null),
            new Page("AdminUser", "用户与库存", "/admin/users", "user:read", null),
            new Page("AdminOrder", "订单管理", "/admin/orders", "order:read", null),
            new Page("AdminSettings", "业务设置", "/admin/settings", "settings:read", null),
            new Page("AdminLog", "操作记录", "/admin/logs", "audit:read", null),
            new Page("AdminRole", "角色管理", "/admin/system/roles", "role:read", null),
            new Page("AdminMenu", "菜单管理", "/admin/system/menus", "menu:read", null),
            new Page("AdminLoginLog", "登录日志", "/admin/log/login", "login-log:read", LOG_DIRECTORY),
            new Page("AdminApiLog", "接口日志", "/admin/log/api", "log-api:read", LOG_DIRECTORY),
            new Page("AdminBusinessLog", "业务日志", "/admin/log/business", "log-business:read", LOG_DIRECTORY),
            new Page("AdminErrorLog", "异常日志", "/admin/log/error", "log-error:read", LOG_DIRECTORY));
    public static final Map<String,String> API = Map.ofEntries(
            Map.entry("/api/admin/settings", "settings:read"),
            Map.entry("/api/admin/settings/update", "settings:update"),
            Map.entry("/api/admin/users/coupons", "coupon:grant"),
            Map.entry("/api/admin/dashboard", "dashboard:read"),
            Map.entry("/api/admin/dashboard/charts", "dashboard:read"),
            Map.entry("/api/admin/operations", "audit:read"),
            Map.entry("/api/admin/orders", "order:read"),
            Map.entry("/api/admin/users/points", "points:grant"),
            Map.entry("/api/admin/products", "product:read"),
            Map.entry("/api/admin/products/image", "product:image"),
            Map.entry("/api/admin/products/create", "product:create"),
            Map.entry("/api/admin/products/update", "product:update"),
            Map.entry("/api/admin/products/delete", "product:delete"),
            Map.entry("/api/admin/products/online", "product:online"),
            Map.entry("/api/admin/users", "user:read"),
            Map.entry("/api/admin/users/detail", "user:detail"),
            Map.entry("/api/admin/users/update", "user:update"),
            Map.entry("/api/admin/users/delete", "user:delete"),
            Map.entry("/api/admin/users/ban", "user:ban"),
            Map.entry("/api/admin/users/activate", "user:activate"),
            Map.entry("/api/admin/users/inventory", "inventory:read"),
            Map.entry("/api/admin/inventory/transfer", "inventory:transfer"),
            Map.entry("/api/admin/inventory/quantity", "inventory:adjust"),
            Map.entry("/api/admin/inventory/list", "inventory:list"),
            Map.entry("/api/admin/inventory/unlist", "inventory:unlist"),
            Map.entry("/api/admin/inventory/delete", "inventory:remove"),
            Map.entry("/api/admin/system/roles/list", "role:read"),
            Map.entry("/api/admin/system/roles/save", "role:write"),
            Map.entry("/api/admin/system/roles/remove", "role:remove"),
            Map.entry("/api/admin/system/roles/grants", "role:read"),
            Map.entry("/api/admin/system/roles/grant", "role:grant"),
            Map.entry("/api/admin/system/menus/tree", "menu:read"),
            Map.entry("/api/admin/system/menus/save", "menu:write"),
            Map.entry("/api/admin/system/menus/remove", "menu:remove"),
            Map.entry("/api/admin/system/users/roles", "user-role:read"),
            Map.entry("/api/admin/system/users/grant", "user-role:grant"),
            Map.entry("/api/admin/system/sessions/revoke", "session:revoke"),
            Map.entry("/api/admin/system/login-logs/page", "login-log:read"),
            Map.entry("/api/admin/system/logs/api/page", "log-api:read"),
            Map.entry("/api/admin/system/logs/api/detail", "log-api:read"),
            Map.entry("/api/admin/system/logs/business/page", "log-business:read"),
            Map.entry("/api/admin/system/logs/business/detail", "log-business:read"),
            Map.entry("/api/admin/system/logs/error/page", "log-error:read"),
            Map.entry("/api/admin/system/logs/error/detail", "log-error:read"));
    public static final Map<String,String> MEMBER_API = Map.ofEntries(
            Map.entry("/api/user/warehouse", "member:Warehouse"),
            Map.entry("/api/user/inventory/list", "member:Warehouse"),
            Map.entry("/api/user/inventory/unlist", "member:Warehouse"),
            Map.entry("/api/user/orders", "member:Order"),
            Map.entry("/api/user/points", "member:Assets"),
            Map.entry("/api/user/messages", "member:Message"),
            Map.entry("/api/user/messages/read", "member:Message"),
            Map.entry("/api/user/profile", "member:Profile"),
            Map.entry("/api/user/profile/update", "member:Profile"),
            Map.entry("/api/market", "member:Market"),
            Map.entry("/api/market/page", "member:Market"),
            Map.entry("/api/market/detail", "member:Market"),
            Map.entry("/api/market/buy", "member:Market"));

    public static boolean requiredAdmin(String code) {
        return protectedCode(code) || "user:read".equals(code);
    }

    public static boolean protectedCode(String code) {
        return code.startsWith("role:") || code.startsWith("menu:") || code.startsWith("user-role:")
                || code.equals("session:revoke");
    }
}
