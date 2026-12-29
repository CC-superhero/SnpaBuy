package com.snapbuy.modules.auth.service;

import com.snapbuy.modules.system.entity.UserAccount;
import com.snapbuy.modules.auth.dto.AuthDtos.*;

public interface SessionService {
    AuthResult issue(UserAccount account);
    String parseUserId(String token);
    AuthResult refresh(String refresh, String clientIp);
    Context context();
    void logout(String header);
    int revokeAll(String id);
    int revoke(Revoke request);
}
