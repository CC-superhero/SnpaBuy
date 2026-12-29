package com.snapbuy.modules.auth.service.impl;

import com.snapbuy.modules.auth.mapper.AccountAccessRepository;
import com.snapbuy.modules.auth.service.AccountAccessService;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import org.springframework.stereotype.Service;

@Service
public class AccountAccessServiceImpl implements AccountAccessService {
    private final AccountAccessRepository users;
    private final Object reader = new Object();
    private Lookup pending = new Lookup();

    private static class Lookup {
        final Set<String> ids = new HashSet<>();
        final CompletableFuture<Map<String, String>> roles = new CompletableFuture<>();
    }

    public AccountAccessServiceImpl(AccountAccessRepository users) { this.users = users; }

    // 只合并正在等待的查询。查询开始即切换批次，后续请求不能复用旧的账号状态。
    @Override
    public Optional<String> activeRole(String id) {
        Lookup lookup;
        boolean leader;
        synchronized (this) {
            lookup = pending;
            leader = lookup.ids.isEmpty();
            lookup.ids.add(id);
        }
        if (leader) {
            synchronized (reader) {
                synchronized (this) { pending = new Lookup(); }
                try {
                    lookup.roles.complete(users.activeRoles(lookup.ids));
                } catch (Throwable failure) {
                    lookup.roles.completeExceptionally(failure);
                    throw failure;
                }
            }
        }
        return Optional.ofNullable(lookup.roles.join().get(id));
    }
}
