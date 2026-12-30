package com.snapbuy.modules.system.service.impl;

import com.snapbuy.modules.auth.service.CurrentUserService;
import com.snapbuy.modules.auth.AccessEvents;
import com.snapbuy.modules.operation.service.OperationLogService;
import com.snapbuy.modules.system.entity.RoleMenu;
import com.snapbuy.modules.system.entity.SysMenu;
import com.snapbuy.modules.system.entity.SysRole;
import com.snapbuy.modules.system.entity.UserAccount;
import com.snapbuy.modules.system.entity.UserRole;
import com.snapbuy.modules.system.mapper.RoleMenuRepository;
import com.snapbuy.modules.system.mapper.SysMenuRepository;
import com.snapbuy.modules.system.mapper.SysRoleRepository;
import com.snapbuy.modules.system.mapper.UserAccountRepository;
import com.snapbuy.modules.system.mapper.UserRoleRepository;
import com.snapbuy.modules.system.service.SystemService;

import com.snapbuy.core.Codes.AuditAction;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.snapbuy.common.BusinessException;
import com.snapbuy.core.secure.PermissionCatalog;
import com.snapbuy.core.secure.utils.SecureUtil;
import com.snapbuy.modules.system.dto.SystemDtos.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SystemServiceImpl implements SystemService {
    private final SysRoleRepository roles;
    private final SysMenuRepository menus;
    private final UserRoleRepository members;
    private final RoleMenuRepository grants;
    private final UserAccountRepository users;
    private final CurrentUserService current;
    private final OperationLogService audit;
    private final AccessEvents events;

    public SystemServiceImpl(SysRoleRepository roles, SysMenuRepository menus, UserRoleRepository members,
                             RoleMenuRepository grants, UserAccountRepository users, CurrentUserService current,
                             OperationLogService audit, AccessEvents events) {
        this.events = events;
        this.roles = roles;
        this.menus = menus;
        this.members = members;
        this.grants = grants;
        this.users = users;
        this.current = current;
        this.audit = audit;
    }

    private UserAccount admin() {
        var user = current.requireAdmin();
        if (!"ADMIN".equals(user.getRole())) throw new BusinessException("需要内置管理员", HttpStatus.FORBIDDEN);
        return user;
    }

    // 所有授权写入先锁同一个内置角色，串行检查成员、菜单树和引用。
    private UserAccount lock() {
        roles.selectOne(Wrappers.<SysRole>query().eq("code", "ADMIN").last("for update"));
        return admin();
    }

    private void check(boolean valid) {
        if (!valid) throw new BusinessException("记录已变更，请刷新后重试", HttpStatus.CONFLICT);
    }

    private SysRole custom(String id, int version) {
        var role = roles.findById(id).orElseThrow(() -> new BusinessException("角色不存在"));
        if (role.builtin) throw new BusinessException("内置角色不可修改");
        check(role.version == version);
        return role;
    }

    private void checkTerminalRemoval(SysRole role) {
        if (role.enabled && (role.userAccess || role.adminAccess) && roles.soleTerminalForAnyUser(role.id))
            throw new BusinessException("部分账号仅通过该角色访问系统，请先为这些账号分配其他有效角色");
    }

    @Override
    public List<SysRole> roles() {
        admin();
        return roles.selectList(Wrappers.<SysRole>query().orderByDesc("builtin").orderByAsc("id"));
    }

    @Override
    @Transactional
    public SysRole saveRole(RoleEdit r) {
        var actor = lock();
        var row = r.id() == null ? new SysRole() : custom(r.id(), r.version());
        String oldCode = row.code;
        if (!r.code().equals(oldCode) && roles.exists(Wrappers.<SysRole>query().eq("code", r.code())))
            throw new BusinessException("角色编码已存在");
        row.code = r.code();
        row.name = r.name().trim();
        boolean reactivated = !row.enabled && r.enabled();
        if (!r.enabled()) checkTerminalRemoval(row);
        row.enabled = r.enabled();
        row.version++;
        if (row.id == null) roles.insert(row);
        else roles.updateById(row);
        audit.log(actor, row.id, AuditAction.ROLE, "保存角色：" + row.name);
        if (r.id() != null) events.roleChanged(oldCode, reactivated);
        return row;
    }

    @Override
    @Transactional
    public void removeRole(Remove r) {
        var actor = lock();
        r.targets().forEach((id, version) -> {
            var role = custom(id, version);
            if (members.exists(Wrappers.<UserRole>query().eq("role_id", id)))
                throw new BusinessException("角色「" + role.name + "」请先解除用户绑定");
            grants.update(null, removed("role_id", id));
            check(roles.update(null, removed("id", id)) == 1);
            audit.log(actor, id, AuditAction.ROLE, "删除角色：" + role.name);
        });
    }

    private <T> com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<T> removed(String key, String id) {
        return Wrappers.<T>update().eq(key, id).set("is_delete", 1)
                .set("updated_by", SecureUtil.getUserId()).set("updated_at", java.time.LocalDateTime.now());
    }

    @Override
    public List<SysMenu> menus() {
        admin();
        return menus.selectList(Wrappers.<SysMenu>query().orderByAsc("sort","id"));
    }

    @Override
    @Transactional
    public SysMenu saveMenu(MenuEdit r) {
        var actor = lock();
        var node = r.id() == null ? new SysMenu() : menus.findById(r.id()).orElseThrow(() -> new BusinessException("菜单不存在"));
        check(node.version == r.version());
        int oldSide = node.side;
        int kind = r.kind() != null ? r.kind() : node.id == null ? 1 : node.kind;
        String code = r.code() == null ? "" : r.code().trim();
        boolean builtin = node.id != null && !customNode(node);
        boolean moved = node.id != null && !Objects.equals(node.parentId, r.parentId());
        boolean changedType = node.kind != kind || node.side != r.side();
        boolean converting = builtin && (changedType || (r.code() != null && !node.code.equals(code))
                || (r.routePath() != null && !r.routePath().isBlank()));
        if (builtin && ("member:UserHome".equals(node.code) || PermissionCatalog.requiredAdmin(node.code))
                && (converting || moved || !r.enabled() || (node.kind == 2 && !r.visible())))
            throw new BusinessException("内置必要菜单受保护");
        if (kind != 2 && r.routePath() != null && !r.routePath().isBlank())
            throw new BusinessException("仅页面可以设置路由地址");
        if (!builtin || converting) {
            if (node.id != null && (converting || changedType || moved)) checkMenuMove(node, kind, r.side());
            // 兼容旧表单提交的完整编号；类型和所属端决定新前缀。
            if (node.id != null && (r.code() == null || code.equals(node.code)))
                code = converting ? node.code.replace(':', '-') : node.code.substring(codePrefix(node).length());
            if (node.id == null && code.isEmpty() && kind == 1) code = IdWorker.getIdStr();
            if (!code.matches("[a-zA-Z0-9_-]{1,64}")) throw new BusinessException("编号请填写 1 至 64 位字母、数字、下划线或短横线");
            node.kind = kind;
            node.side = r.side();
            node.code = codePrefix(node) + code;
            if (menus.exists(Wrappers.<SysMenu>query().ne(node.id != null, "id", node.id).eq("code", node.code)))
                throw new BusinessException("编号已存在");
            node.routeKey = kind == 2 ? checkedPath(node, r.routePath() == null ? node.routeKey : r.routePath()) : null;
        }
        if (node.kind == 3 && r.parentId() == null) throw new BusinessException("请选择按钮所属菜单");
        boolean directoryOnly = checkParentPath(node, r.parentId());
        // 内置页面在启用的纯目录间重新分组不改变其接口权限。
        if (builtin && !converting && moved && (kind == 3 || !directoryOnly || !checkParentPath(node, node.parentId)))
            checkMenuMove(node, kind, r.side());
        node.name = r.name().trim();
        if (r.menuAlias() != null) node.menuAlias = r.menuAlias().trim();
        if (r.remark() != null) node.remark = r.remark().trim();
        if (r.icon() != null) node.icon = r.icon().trim();
        node.parentId = r.parentId();
        node.sort = r.sort();
        node.visible = node.kind != 3 && r.visible();
        node.enabled = r.enabled();
        node.version++;
        if (node.id == null) menus.insert(node);
        else menus.updateById(node);
        audit.log(actor, node.id, AuditAction.MENU, "保存菜单：" + node.name);
        if (r.id() != null) events.menuChanged(Math.min(oldSide, node.side));
        return node;
    }

    private boolean checkParentPath(SysMenu node, String parentId) {
        var seen = new HashSet<String>();
        boolean directoryOnly = true;
        while (parentId != null) {
            if (parentId.equals(node.id) || !seen.add(parentId)) throw new BusinessException("不能选择自身或下级菜单");
            var p = menus.findById(parentId).orElseThrow(() -> new BusinessException("上级菜单不存在"));
            if (p.kind == 3 || p.side != node.side) throw new BusinessException("上级必须是同端菜单，按钮不能添加子项");
            if (p.kind != 1 || !p.enabled) directoryOnly = false;
            parentId = p.parentId;
        }
        return directoryOnly;
    }

    private void checkMenuMove(SysMenu node, int kind, int side) {
        var children = new HashMap<String, List<String>>();
        for (var row : menus.selectList(Wrappers.<SysMenu>query().select("id", "parent_id")))
            children.computeIfAbsent(row.parentId, key -> new ArrayList<>()).add(row.id);
        if (children.containsKey(node.id) && (kind == 3 || node.side != side))
            throw new BusinessException("请先移出子项，再修改所属端或改为按钮");
        // 目录可能没有直接授权，但移动后会改变下级的授权路径。
        var affected = new ArrayList<String>();
        affected.add(node.id);
        for (int i = 0; i < affected.size(); i++) {
            var next = children.remove(affected.get(i));
            if (next != null) affected.addAll(next);
        }
        if (grants.exists(Wrappers.<RoleMenu>query().in("menu_id", affected)))
            throw new BusinessException("请先在角色管理中解除该菜单及子项的授权，再修改菜单结构或转为自定义菜单");
    }

    private static String codePrefix(SysMenu node) {
        if (node.kind == 1) return "dir:";
        return (node.side == 1 ? "member:" : "") + (node.kind == 2 ? "page:" : "custom:");
    }

    private static boolean customNode(SysMenu node) {
        return node.code.startsWith(codePrefix(node));
    }

    private String checkedPath(SysMenu node, String input) {
        String path = input == null ? "" : input.trim();
        String root = node.side == 1 ? "/user/" : "/admin/";
        if (!path.matches(root + "[a-zA-Z0-9_-]+(/[a-zA-Z0-9_-]+)*"))
            throw new BusinessException("请输入以 " + root + " 开头的站内路径，支持字母、数字、下划线、短横线和多级目录");
        var normalized = path.toLowerCase(Locale.ROOT);
        if (PermissionCatalog.PAGES.stream().anyMatch(page -> page.path().equals(normalized))
                || Set.of("/admin/empty", "/user/products", "/user/warehouse", "/user/orders", "/user/pending",
                "/user/assets", "/user/profile", "/user/messages", "/user/market", "/user/checkout", "/user/market-checkout").contains(normalized))
            throw new BusinessException("该地址已由系统页面使用");
        if (menus.exists(Wrappers.<SysMenu>query().ne(node.id != null, "id", node.id).apply("lower(route_key) = {0}", normalized)))
            throw new BusinessException("路由地址已存在");
        return path;
    }

    @Override
    @Transactional
    public void removeMenu(Remove r) {
        var actor = lock();
        var targets = r.targets();
        // 删除前检查整批，避免先删除子项后同批删除原本不可选的父项。
        if (menus.exists(Wrappers.<SysMenu>query().in("parent_id", targets.keySet())))
            throw new BusinessException("仅允许删除没有子项的自定义菜单或按钮");
        int affectedSide = 2;
        for (var id : targets.keySet()) {
            var node = menus.findById(id).orElseThrow(() -> new BusinessException("菜单不存在"));
            check(node.version == targets.get(id));
            if (!customNode(node)) throw new BusinessException("内置菜单或按钮不可删除");
            grants.update(null, removed("menu_id", id));
            check(menus.update(null, this.<SysMenu>removed("id", id).set("code", "removed:" + id)) == 1);
            audit.log(actor, id, AuditAction.MENU, "删除" + (node.kind == 3 ? "按钮：" : "菜单：") + node.name + "（" + node.code + "）");
            if (node.side == 1) affectedSide = 1;
        }
        events.menuChanged(affectedSide);
    }

    @Override
    @Transactional(readOnly = true)
    public RoleMenus roleMenus(Key r) {
        admin();
        var role = roles.findById(r.id()).orElseThrow(() -> new BusinessException("角色不存在"));
        return roleMenus(role);
    }

    private RoleMenus roleMenus(SysRole role) {
        boolean member = role.builtin && "USER".equals(role.code);
        boolean administrator = role.builtin && "ADMIN".equals(role.code);
        var all = menus.selectList(Wrappers.<SysMenu>query().eq(member, "side", 1).orderByAsc("sort","id"));
        var byId = new HashMap<String, SysMenu>();
        all.forEach(m -> byId.put(m.id, m));
        var available = all.stream().filter(m -> {
            for (var p = m; p != null; p = byId.get(p.parentId))
                if (!administrator && PermissionCatalog.protectedCode(p.code)) return false;
            return true;
        }).toList();
        var locked = available.stream().filter(m -> member ? "member:UserHome".equals(m.code)
                : administrator && PermissionCatalog.requiredAdmin(m.code)).map(m -> m.id).toList();
        var ids = grants.selectList(Wrappers.<RoleMenu>query().eq("role_id", role.id)).stream().map(g -> g.menuId).toList();
        return new RoleMenus(ids, String.valueOf(role.version), available, locked, role.userAccess, role.adminAccess);
    }

    @Override
    @Transactional
    public void grantMenus(Grants r) {
        var actor = lock();
        var role = roles.findById(r.id()).orElseThrow(() -> new BusinessException("角色不存在"));
        var before = roleMenus(role);
        check(before.version().equals(r.version()));
        if ((r.userAccess() == null) != (r.adminAccess() == null)) throw new BusinessException("请完整指定终端权限");
        if (r.userAccess() != null) {
            if (role.builtin && (role.userAccess != r.userAccess() || role.adminAccess != r.adminAccess()))
                throw new BusinessException("内置角色的终端权限不可更改");
            if (!r.userAccess() && !r.adminAccess()) checkTerminalRemoval(role);
            role.userAccess = r.userAccess();
            role.adminAccess = r.adminAccess();
        }
        var available = new HashMap<String, SysMenu>();
        before.menus().forEach(m -> available.put(m.id, m));
        var selected = new HashSet<>(r.ids());
        if (!selected.containsAll(before.lockedIds())) throw new BusinessException("不能取消内置角色的必要权限");
        for (String id : r.ids()) {
            var node = available.get(id);
            boolean existing = before.ids().contains(id);
            if (node == null || (!node.enabled && !existing))
                throw new BusinessException("权限不可分配");
            if (node.side == 1 ? !role.userAccess : !role.adminAccess)
                throw new BusinessException("请先为该角色开通对应终端");
            var parent = node.parentId;
            while (parent != null) {
                var ancestor = available.get(parent);
                if (ancestor == null || (!ancestor.enabled && !existing)) throw new BusinessException("上级菜单不可用");
                if (ancestor.kind == 2 && !selected.contains(parent)) throw new BusinessException("请同时选择上级页面");
                selected.add(parent);
                parent = ancestor.parentId;
            }
        }
        for (var id : before.ids()) if (!selected.contains(id))
            grants.update(null, this.<RoleMenu>removed("role_id", r.id()).eq("menu_id", id));
        for (var id : selected) if (!before.ids().contains(id) && grants.restore(r.id(), id, actor.getId()) == 0) {
            var link = new RoleMenu();
            link.roleId = r.id();
            link.menuId = id;
            grants.insert(link);
        }
        role.version++;
        roles.updateById(role);
        audit.log(actor, role.id, AuditAction.GRANT, role.name + "（用户端" + (role.userAccess ? "开" : "关")
                + "，管理端" + (role.adminAccess ? "开" : "关") + "）：" + r.reason());
        events.roleChanged(role.code, false);
    }

    @Override
    public Selection userRoles(Key r) {
        admin();
        var rows = members.selectList(Wrappers.<UserRole>query().eq("user_id", r.id()).orderByAsc("role_id"));
        String version = rows.stream().map(row -> row.id + ":" + row.getUpdatedAt())
                .collect(java.util.stream.Collectors.joining(","));
        return new Selection(rows.stream().map(row -> row.roleId).toList(), version);
    }

    @Override
    @Transactional
    public void grantRoles(Grants r) {
        var actor = lock();
        if (actor.getId().equals(r.id())) throw new BusinessException("不能修改自己的角色");
        var target = users.lockById(r.id()).orElseThrow(() -> new BusinessException("用户不存在"));
        if (target.isDeleted()) throw new BusinessException("账号已注销");
        var before = userRoles(new Key(r.id()));
        check(before.version().equals(r.version()));
        var selected = new HashSet<>(r.ids());
        var administrator = roles.selectOne(Wrappers.<SysRole>query().eq("code", "ADMIN"));
        if (before.ids().contains(administrator.id) && !selected.contains(administrator.id))
            throw new BusinessException("管理员账号必须保留管理员角色");
        if (selected.contains(administrator.id))
            selected.add(roles.selectOne(Wrappers.<SysRole>query().eq("code", "USER")).id);
        boolean hasTerminal = false;
        for (String id : selected) {
            var role = roles.findById(id).orElseThrow(() -> new BusinessException("角色不存在"));
            if (!role.enabled && !before.ids().contains(id)) throw new BusinessException("角色已停用");
            hasTerminal |= role.enabled && (role.userAccess || role.adminAccess);
        }
        if (!hasTerminal) throw new BusinessException("请至少选择一个已启用且开通终端的角色");
        for (String id : selected) {
            if (!before.ids().contains(id) && members.restore(r.id(), id, actor.getId()) == 0) {
                var link = new UserRole();
                link.userId = r.id();
                link.roleId = id;
                members.insert(link);
            }
        }
        for (String id : before.ids()) if (!selected.contains(id))
            members.update(null, this.<UserRole>removed("user_id", r.id()).eq("role_id", id));
        audit.log(actor, target.getId(), AuditAction.ASSIGN, target.getNickname() + "：" + r.reason());
        events.userChanged(target.getId());
    }
}
