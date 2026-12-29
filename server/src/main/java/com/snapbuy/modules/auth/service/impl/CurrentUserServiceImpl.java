package com.snapbuy.modules.auth.service.impl;

import com.snapbuy.common.BusinessException;
import com.snapbuy.modules.system.entity.UserAccount;
import com.snapbuy.modules.system.mapper.UserAccountRepository;
import com.snapbuy.modules.auth.service.CurrentUserService;
import org.springframework.http.HttpStatus;
import com.snapbuy.core.secure.utils.SecureUtil;
import org.springframework.stereotype.Service;

@Service
public class CurrentUserServiceImpl implements CurrentUserService {
    private final UserAccountRepository users;
    public CurrentUserServiceImpl(UserAccountRepository users) { this.users = users; }

    @Override
    public String currentId() {
        String id = SecureUtil.getUserId();
        if (id == null) {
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
        var principal = SecureUtil.getUser();
        if (principal.access() != null ? !principal.access().backend() : !"ADMIN".equals(user.getRole())) throw new BusinessException("需要管理员权限", HttpStatus.FORBIDDEN);
        return user;
    }
}
