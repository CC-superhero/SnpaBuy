package com.snapbuy.modules.system.controller;

import com.snapbuy.modules.system.entity.SysMenu;
import com.snapbuy.modules.system.entity.SysRole;

import com.snapbuy.modules.system.dto.SystemDtos.*;
import java.util.List;
import com.snapbuy.modules.system.service.SystemService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/system")
public class SystemController {
    private final SystemService system;
    public SystemController(SystemService system) { this.system = system; }

    @PostMapping("/roles/list")
    public List<SysRole> roles() {
        return system.roles();
    }

    @PostMapping("/roles/save")
    public SysRole saveRole(@Valid @RequestBody RoleEdit request) {
        return system.saveRole(request);
    }

    @PostMapping("/roles/remove")
    public void removeRole(@Valid @RequestBody Remove request) {
        system.removeRole(request);
    }

    @PostMapping("/roles/grants")
    public RoleMenus roleMenus(@Valid @RequestBody Key request) {
        return system.roleMenus(request);
    }

    @PostMapping("/roles/grant")
    public void grantMenus(@Valid @RequestBody Grants request) {
        system.grantMenus(request);
    }

    @PostMapping("/menus/tree")
    public List<SysMenu> menus() {
        return system.menus();
    }

    @PostMapping("/menus/save")
    public SysMenu saveMenu(@Valid @RequestBody MenuEdit request) {
        return system.saveMenu(request);
    }

    @PostMapping("/menus/remove")
    public void removeMenu(@Valid @RequestBody Remove request) {
        system.removeMenu(request);
    }

    @PostMapping("/users/roles")
    public Selection userRoles(@Valid @RequestBody Key request) {
        return system.userRoles(request);
    }

    @PostMapping("/users/grant")
    public void grantRoles(@Valid @RequestBody Grants request) {
        system.grantRoles(request);
    }
}
