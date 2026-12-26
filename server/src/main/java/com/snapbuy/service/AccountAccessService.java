package com.snapbuy.service;

import java.util.Optional;

public interface AccountAccessService {
    Optional<String> activeRole(Long id);
}
