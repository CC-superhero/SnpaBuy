package com.snapbuy.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.snapbuy.entity.UserAccount;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Repository
public class AccountAccessRepository {
    private final UserAccountRepository users;

    public AccountAccessRepository(UserAccountRepository users) { this.users = users; }

    public Map<Long, String> activeRoles(Set<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        return users.selectList(Wrappers.<UserAccount>lambdaQuery()
                .select(UserAccount::getId, UserAccount::getRole).in(UserAccount::getId, ids)
                .eq(UserAccount::isBanned, false).eq(UserAccount::isDeleted, false))
                .stream().collect(Collectors.toMap(UserAccount::getId, UserAccount::getRole));
    }
}
