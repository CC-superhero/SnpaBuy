package com.snapbuy.service.impl;

import com.snapbuy.common.BusinessException;
import com.snapbuy.dto.AuthDtos;
import com.snapbuy.dto.Requests;
import com.snapbuy.dto.UserListRow;
import com.snapbuy.entity.UserAccount;
import com.snapbuy.repository.UserAccountRepository;
import com.snapbuy.service.CurrentUserService;
import com.snapbuy.service.ImageStorageService;
import com.snapbuy.service.OperationLogService;
import com.snapbuy.service.UserService;
import java.util.List;
import java.util.Map;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class UserServiceImpl implements UserService {
    private final CurrentUserService current;
    private final UserAccountRepository users;
    private final PasswordEncoder passwords;
    private final ImageStorageService images;
    private final OperationLogService logs;

    public UserServiceImpl(CurrentUserService current, UserAccountRepository users, PasswordEncoder passwords,
                           ImageStorageService images, OperationLogService logs) {
        this.current = current;
        this.users = users;
        this.passwords = passwords;
        this.images = images;
        this.logs = logs;
    }

    @Override
    public List<UserListRow> users(Long inviterId, String keyword, String nickname, String phone, String status) {
        current.requireAdmin();
        if (inviterId != null && users.findById(inviterId).isEmpty()) throw new BusinessException("用户不存在");
        return users.searchUsers(inviterId, keyword.trim(), nickname.trim(), phone.trim(), status);
    }

    @Override
    public AuthDtos.UserView user(Long id) {
        current.requireAdmin();
        return AuthDtos.UserView.from(users.findById(id).orElseThrow(() -> new BusinessException("用户不存在")));
    }

    @Override
    @Transactional
    public AuthDtos.UserView editUser(Long id, Requests.UserEdit input, Map<String, MultipartFile> files) {
        UserAccount actor = current.requireAdmin();
        UserAccount target = users.lockById(id).orElseThrow(() -> new BusinessException("用户不存在"));
        if (target.isDeleted()) throw new BusinessException("已注销账号不能编辑");
        if (input.phone() != null && !input.phone().isBlank() && !input.phone().equals(target.getPhone())) {
            if (users.findByPhone(input.phone()).isPresent()) throw new BusinessException("该手机号已被其他账号使用");
            target.setPhone(input.phone());
        }
        if (input.newPassword() != null && !input.newPassword().isBlank()) {
            if (input.newPassword().length() < 6) throw new BusinessException("新密码至少需要 6 位");
            target.setPasswordHash(passwords.encode(input.newPassword()));
        }
        if (input.nickname() != null && (!input.nickname().matches("[\\p{IsHan}]+") || input.nickname().isBlank()))
            throw new BusinessException("昵称必须包含汉字");
        if (input.nickname() != null) target.setNickname(input.nickname());
        target.setFullName(input.fullName()); target.setAddress(input.address()); target.setBankCard(input.bankCard());
        images.updateProfile(target, files, input.avatarUrl(), input.wechatCode(), input.alipayCode());
        target.setIdCard(input.idCard());
        users.updateById(target);
        logs.log(actor, id, "编辑用户", target.getNickname() + "，已更新个人资料");
        return AuthDtos.UserView.from(target);
    }

    @Override
    @Transactional
    public AuthDtos.UserView setBanned(Long id, boolean banned) {
        UserAccount actor = current.requireAdmin();
        UserAccount target = users.lockById(id).orElseThrow(() -> new BusinessException("用户不存在"));
        if (target.isDeleted()) throw new BusinessException("已注销账号不能更改状态");
        if (target.getId().equals(actor.getId()) && banned) throw new BusinessException("不能封禁当前管理员账号");
        target.setBanned(banned);
        users.updateById(target);
        logs.log(actor, id, banned ? "封禁用户" : "恢复用户", target.getNickname() + (banned ? "，已禁止登录" : "，已恢复登录"));
        return AuthDtos.UserView.from(target);
    }

    @Override
    @Transactional
    public void deleteUser(Long id) {
        UserAccount actor = current.requireAdmin();
        UserAccount target = users.lockById(id).orElseThrow(() -> new BusinessException("用户不存在"));
        if (target.getId().equals(actor.getId())) throw new BusinessException("不能注销当前管理员账号");
        if (target.isDeleted()) throw new BusinessException("账号已经注销");
        String nickname = target.getNickname();
        target.setDeleted(true); target.setBanned(true); target.setPhone("DELETED-" + target.getId());
        target.setInviteCode("GONE" + target.getId()); target.setNickname("已注销用户"); target.setPasswordHash("");
        target.setFullName(null); target.setAddress(null); target.setBankCard(null); target.setIdCard(null);
        images.updateProfile(target, Map.of(), null, null, null);
        users.updateById(target);
        logs.log(actor, id, "注销用户", nickname + "，已清除个人资料并停用账号");
    }
}
