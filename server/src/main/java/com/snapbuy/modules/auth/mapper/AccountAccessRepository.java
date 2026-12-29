package com.snapbuy.modules.auth.mapper;

import com.snapbuy.modules.system.mapper.UserAccountRepository;

import com.snapbuy.modules.system.entity.UserAccount;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Repository
public class AccountAccessRepository {
    private final UserAccountRepository users;

    public AccountAccessRepository(UserAccountRepository users) { this.users = users; }

    public Map<String, String> activeRoles(Set<String> ids) {
        if (ids.isEmpty()) return Map.of();
        return users.activeAccounts(ids)
                .stream().collect(Collectors.toMap(UserAccount::getId, UserAccount::getRole));
    }
}
