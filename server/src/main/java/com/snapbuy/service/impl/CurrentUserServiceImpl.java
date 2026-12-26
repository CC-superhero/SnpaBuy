package com.snapbuy.service.impl;

import com.snapbuy.common.BusinessException;
import com.snapbuy.entity.UserAccount;
import com.snapbuy.repository.UserAccountRepository;
import com.snapbuy.service.CurrentUserService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class CurrentUserServiceImpl implements CurrentUserService {
    private final UserAccountRepository users;
    public CurrentUserServiceImpl(UserAccountRepository users) { this.users = users; }

    @Override
    public Long currentId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Long id)) {
            throw new BusinessException("请先登录", HttpStatus.UNAUTHORIZED);
        }
        return id;
    }

    @Override
    public UserAccount current() {
        return requireActive(users.findById(currentId()).orElse(null));
    }

    @Override
    public UserAccount requireActive(UserAccount user) {
        if (user == null) throw new BusinessException("账号不存在", HttpStatus.UNAUTHORIZED);
        if (user.isDeleted()) throw new BusinessException("账号已注销", HttpStatus.FORBIDDEN);
        if (user.isBanned()) throw new BusinessException("账号已封禁", HttpStatus.FORBIDDEN);
        return user;
    }

    @Override
    public UserAccount requireAdmin() {
        UserAccount user = current();
        if (!"ADMIN".equals(user.getRole())) throw new BusinessException("需要管理员权限", HttpStatus.FORBIDDEN);
        return user;
    }
}
