package com.snapbuy.modules.system.service.impl;

import com.snapbuy.modules.auth.AccessEvents;
import com.snapbuy.modules.system.entity.RoleMenu;
import com.snapbuy.modules.system.entity.SysMenu;
import com.snapbuy.modules.system.entity.SysRole;
import com.snapbuy.modules.system.entity.UserRole;
import com.snapbuy.modules.system.mapper.RoleMenuRepository;
import com.snapbuy.modules.system.mapper.SysMenuRepository;
import com.snapbuy.modules.system.mapper.SysRoleRepository;
import com.snapbuy.modules.system.mapper.UserRoleRepository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.snapbuy.modules.auth.dto.AuthDtos.Access;
import com.snapbuy.modules.system.service.PermissionService;
import java.util.*;
import org.springframework.stereotype.Service;
import static com.snapbuy.core.secure.PermissionCatalog.*;

@Service
public class PermissionServiceImpl implements PermissionService {
    private final SysRoleRepository roles;
    private final SysMenuRepository menus;
    private final UserRoleRepository members;
    private final RoleMenuRepository grants;
    private final AccessEvents events;

    public PermissionServiceImpl(SysRoleRepository roles, SysMenuRepository menus,
                                 UserRoleRepository members, RoleMenuRepository grants, AccessEvents events) {
        this.events = events;
        this.roles = roles;
        this.menus = menus;
        this.members = members;
        this.grants = grants;
    }

    private SysRole builtin(String code, String name) {
        var role = new SysRole();
        role.code = code;
        role.name = name;
        role.builtin = role.enabled = true;
        role.userAccess = true;
        role.adminAccess = "ADMIN".equals(code);
        roles.insert(role);
        return role;
    }

    private void bind(String userId, String roleId) {
        var link = new UserRole();
        link.userId = userId;
        link.roleId = roleId;
        members.insert(link);
    }

    @Override
    public void bindUser(String userId) {
        bind(userId, roles.selectOne(Wrappers.<SysRole>query().eq("code","USER")).id);
    }

    private SysMenu menu(String role, String parent, String code, String name, String route, int sort, int side) {
        var node = new SysMenu();
        node.parentId = parent;
        node.side = side;
        node.kind = route == null ? 3 : 2;
        node.name = name;
        node.code = code;
        node.routeKey = route;
        node.enabled = true;
        node.visible = route != null;
        node.sort = sort;
        return grant(role, node);
    }

    private SysMenu directory(String role, String code, String name, int sort, int side) {
        var node = new SysMenu();
        node.side = side;
        node.kind = 1;
        node.name = name;
        node.code = code;
        node.enabled = true;
        node.visible = true;
        node.sort = sort;
        return grant(role, node);
    }

    private SysMenu grant(String role, SysMenu node) {
        menus.insert(node);
        var link = new RoleMenu();
        link.roleId = role;
        link.menuId = node.id;
        grants.insert(link);
        return node;
    }

    @Override
    public void initialize(String adminId) {
        var member = builtin("USER", "普通用户");
        var admin = builtin("ADMIN", "管理员");
        bind(adminId, member.id);
        bind(adminId, admin.id);
        int sort = 0;
        var names = List.of("抢购大厅", "商品列表", "闲置好物", "我的仓库", "我的订单", "积分优惠券", "站内信", "个人资料");
        for (var route : List.of("UserHome","Product","Market","Warehouse","Order","Assets","Message","Profile"))
            menu(member.id, null, "member:" + route, names.get(sort), route, ++sort, 1);
        Map<String,String> parents = new HashMap<>();
        var actions = new TreeSet<>(API.values());
        actions.addAll(List.of("contact:read","user:sensitive","user:phone","user:password","log-error:stack"));
        String logDirectoryId = null;
        for (var page : PAGES) {
            String parentId = null;
            if (LOG_DIRECTORY.equals(page.parent())) {
                if (logDirectoryId == null)
                    logDirectoryId = directory(admin.id, LOG_DIRECTORY, LOG_DIRECTORY_NAME, ++sort, 2).id;
                parentId = logDirectoryId;
            }
            var node = menu(admin.id, parentId, page.code(), page.name(), page.route(), ++sort, 2);
            parents.put(page.code().split(":")[0], node.id);
            actions.remove(page.code());
        }
        for (String code : actions)
            menu(admin.id, parents.getOrDefault(code.split(":")[0], parents.get("user")), code, code, null, ++sort, 2);
    }

    @Override
    public Access resolve(String userId) {
        var revision = events.revision();
        var active = roles.activeRoles(userId);
        var codes = active.stream().map(r -> r.code).toList();
        boolean member = active.stream().anyMatch(r -> r.userAccess);
        boolean backend = active.stream().anyMatch(r -> r.adminAccess);
        var nodes = roles.grants(userId);
        var directories = menus.selectList(Wrappers.<SysMenu>query().eq("kind", 1).eq("enabled", true));
        var byId = new HashMap<String,SysMenu>();
        directories.forEach(n -> byId.put(n.id, n));
        nodes.stream().filter(n -> codes.contains("ADMIN") || !protectedCode(n.code)).forEach(n -> byId.put(n.id, n));
        var permissions = new ArrayList<String>();
        var routes = new ArrayList<String>();
        var pagePaths = new ArrayList<String>();
        var titles = new LinkedHashMap<String,String>();
        var groups = new LinkedHashMap<String,String>();
        var icons = new LinkedHashMap<String,String>();
        var ordered = new TreeMap<String,String>();
        String home = null;
        for (var node : nodes) {
            if (protectedCode(node.code) && !codes.contains("ADMIN")) continue;
            boolean visible = node.visible;
            var group = new ArrayDeque<String>();
            var position = new ArrayDeque<String>();
            position.add(sortKey(node));
            var parent = node.parentId;
            var seen = new HashSet<String>();
            while (parent != null && byId.containsKey(parent) && seen.add(parent)) {
                var ancestor = byId.get(parent);
                visible &= ancestor.visible;
                group.addFirst(ancestor.name);
                position.addFirst(sortKey(ancestor));
                parent = ancestor.parentId;
            }
            if (parent != null) continue;
            if (node.kind == 1) continue;
            permissions.add(node.code);
            if (node.kind != 2) continue;
            // 内置页面存路由名，自定义页面存站内路径。隐藏导航不撤销直接访问权限。
            if (node.routeKey.startsWith("/")) pagePaths.add(node.routeKey);
            if (visible) ordered.put(String.join("/", position), node.routeKey);
            titles.put(node.routeKey, node.name);
            if (node.icon != null && !node.icon.isBlank()) icons.put(node.routeKey, node.icon);
            if (!group.isEmpty()) groups.put(node.routeKey, String.join(" / ", group));
        }
        routes.addAll(ordered.values());
        for (var route : routes) {
            if (home == null || "Dashboard".equals(route))
                home = route.startsWith("/admin/") ? route :
                        PAGES.stream().filter(p -> p.route().equals(route)).map(Page::path).findFirst().orElse(null);
        }
        if (!backend) home = "/user";
        else if (home == null) home = "/admin/empty";
        return new Access(home, member, backend, revision, codes, permissions, routes, titles, groups, icons, pagePaths);
    }

    private static String sortKey(SysMenu node) {
        return Long.toString(10_000_000_000L + node.sort) + ":" + node.id;
    }
}
