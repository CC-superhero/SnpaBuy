package com.snapbuy.modules.auth.service;

import java.util.Optional;

public interface AccountAccessService {
    Optional<String> activeRole(String id);
}
