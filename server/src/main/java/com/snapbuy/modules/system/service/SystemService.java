package com.snapbuy.modules.system.service;

import com.snapbuy.modules.system.entity.SysMenu;
import com.snapbuy.modules.system.entity.SysRole;

import com.snapbuy.modules.system.dto.SystemDtos.*;
import java.util.List;

public interface SystemService {
    List<SysRole> roles();
    SysRole saveRole(RoleEdit request);
    void removeRole(Remove request);
    RoleMenus roleMenus(Key request);
    void grantMenus(Grants request);
    List<SysMenu> menus();
    SysMenu saveMenu(MenuEdit request);
    void removeMenu(Remove request);
    Selection userRoles(Key request);
    void grantRoles(Grants request);
}
