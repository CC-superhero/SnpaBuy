package com.snapbuy.service;

import com.snapbuy.entity.UserAccount;

public interface CurrentUserService {
    Long currentId();

    UserAccount current();

    UserAccount requireActive(UserAccount user);

    UserAccount requireAdmin();
}
