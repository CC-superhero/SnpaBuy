package com.snapbuy.modules.system.service;

import com.snapbuy.modules.auth.dto.AuthDtos.Access;

public interface PermissionService {
    void initialize(String adminId);
    void bindUser(String userId);
    Access resolve(String userId);
}
