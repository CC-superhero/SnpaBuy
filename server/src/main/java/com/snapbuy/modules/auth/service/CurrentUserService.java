package com.snapbuy.modules.auth.service;

import com.snapbuy.modules.system.entity.UserAccount;

public interface CurrentUserService {
    String currentId();

    UserAccount current();

    UserAccount requireActive(UserAccount user);

    UserAccount requireAdmin();
}
