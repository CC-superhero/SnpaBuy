package com.snapbuy.modules.system.service.impl;

import com.snapbuy.core.Codes.*;

import com.snapbuy.common.BusinessException;
import com.snapbuy.modules.auth.dto.AuthDtos;
import com.snapbuy.common.dto.Requests;
import com.snapbuy.modules.system.dto.UserListRow;
import com.snapbuy.modules.system.entity.UserAccount;
import com.snapbuy.modules.system.mapper.UserAccountRepository;
import com.snapbuy.modules.auth.service.CurrentUserService;
import com.snapbuy.modules.resource.service.ImageStorageService;
import com.snapbuy.modules.operation.service.OperationLogService;
import com.snapbuy.modules.system.service.UserService;
import static com.snapbuy.core.secure.utils.SecureUtil.*;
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
    private final com.snapbuy.modules.auth.service.SessionService sessions;
    private final OperationLogService logs;

    public UserServiceImpl(CurrentUserService current, UserAccountRepository users, PasswordEncoder passwords,
                           ImageStorageService images, OperationLogService logs, com.snapbuy.modules.auth.service.SessionService sessions) {
        this.sessions = sessions;
        this.current = current;
        this.users = users;
        this.passwords = passwords;
        this.images = images;
        this.logs = logs;
    }

    private AuthDtos.UserView view(UserAccount u) {
        boolean sensitive = permitted("user:sensitive");
        return new AuthDtos.UserView(u.getId(), contact(u.getPhone()), u.getNickname(), u.getInviteCode(), u.getInviterId(),
                u.getRole(), u.isBanned(), u.isDeleted(), u.getPoints(), sensitive ? u.getFullName() : null,
                sensitive ? u.getAddress() : null, sensitive ? u.getBankCard() : null, sensitive ? u.getWechatCode() : null,
                sensitive ? u.getAlipayCode() : null, u.getAvatarUrl(), sensitive ? u.getIdCard() : null);
    }

    private void checkTarget(UserAccount target) {
        if ("ADMIN".equals(target.getRole()) && !"ADMIN".equals(getUser().role()))
            throw new BusinessException("无权操作管理员账号");
    }

    @Override
    public List<UserListRow> users(String inviterId, String keyword, String nickname, String phone, AccountState status) {
        current.requireAdmin();
        if (inviterId != null && users.findById(inviterId).isEmpty()) throw new BusinessException("用户不存在");
        var rows = users.searchUsers(inviterId, keyword.trim(), nickname.trim(), phone.trim(), status);
        if (permitted("contact:read")) return rows;
        return rows.stream().map(r -> new UserListRow(r.id(), r.nickname(), contact(r.phone()), r.banned(),
                r.deleted(), r.points(), r.inviteCode(), r.inviterId(), r.inviterNickname(), r.role())).toList();
    }

    @Override
    public AuthDtos.UserView user(String id) {
        current.requireAdmin();
        return view(users.findById(id).orElseThrow(() -> new BusinessException("用户不存在")));
    }

    @Override
    @Transactional
    public AuthDtos.UserView editUser(String id, Requests.UserEdit input, Map<String, MultipartFile> files) {
        UserAccount actor = current.requireAdmin();
        UserAccount target = users.lockById(id).orElseThrow(() -> new BusinessException("用户不存在"));
        checkTarget(target);
        if (target.isDeleted()) throw new BusinessException("已注销账号不能编辑");
        if (input.phone() != null && !input.phone().isBlank() && !input.phone().equals(target.getPhone())) {
            if (!permitted("user:phone")) throw new BusinessException("无权更改手机号");
            if (users.findByPhone(input.phone()).isPresent()) throw new BusinessException("该手机号已被其他账号使用");
            sessions.revokeAll(id);
            target.setPhone(input.phone());
        }
        if (input.newPassword() != null && !input.newPassword().isBlank()) {
            if (!permitted("user:password")) throw new BusinessException("无权修改密码");
            if (input.newPassword().length() < 6) throw new BusinessException("新密码至少需要 6 位");
            sessions.revokeAll(id);
            target.setPasswordHash(passwords.encode(input.newPassword()));
        }
        if (input.nickname() != null && (!input.nickname().matches("[\\p{IsHan}]+") || input.nickname().isBlank()))
            throw new BusinessException("昵称必须包含汉字");
        if (input.nickname() != null) target.setNickname(input.nickname());
        if (permitted("user:sensitive")) {
            target.setFullName(input.fullName()); target.setAddress(input.address()); target.setBankCard(input.bankCard());
            images.updateProfile(target, files, input.avatarUrl(), input.wechatCode(), input.alipayCode());
            target.setIdCard(input.idCard());
        }
        users.updateById(target);
        logs.log(actor, id, AuditAction.EDIT_USER, target.getNickname() + "，已更新个人资料");
        return view(target);
    }

    @Override
    @Transactional
    public AuthDtos.UserView setBanned(String id, boolean banned) {
        users.lockAdminRole();
        UserAccount actor = current.requireAdmin();
        UserAccount target = users.lockById(id).orElseThrow(() -> new BusinessException("用户不存在"));
        checkTarget(target);
        if (target.isDeleted()) throw new BusinessException("已注销账号不能更改状态");
        if (target.getId().equals(actor.getId()) && banned) throw new BusinessException("不能封禁当前管理员账号");
        if (banned) sessions.revokeAll(id);
        target.setBanned(banned);
        users.updateById(target);
        logs.log(actor, id, banned ? AuditAction.BAN : AuditAction.ACTIVATE, target.getNickname() + (banned ? "，已禁止登录" : "，已恢复登录"));
        return view(target);
    }

    @Override
    @Transactional
    public void deleteUser(String id) {
        users.lockAdminRole();
        UserAccount actor = current.requireAdmin();
        UserAccount target = users.lockById(id).orElseThrow(() -> new BusinessException("用户不存在"));
        if (target.getId().equals(actor.getId())) throw new BusinessException("不能注销当前管理员账号");
        checkTarget(target);
        if (target.isDeleted()) throw new BusinessException("账号已经注销");
        String nickname = target.getNickname();
        sessions.revokeAll(id);
        target.setDeleted(true); target.setPhone("DELETED-" + target.getId());
        target.setInviteCode("GONE" + target.getId()); target.setNickname("已注销用户"); target.setPasswordHash("");
        target.setFullName(null); target.setAddress(null); target.setBankCard(null); target.setIdCard(null);
        images.updateProfile(target, Map.of(), null, null, null);
        users.updateById(target);
        logs.log(actor, id, AuditAction.CLOSE_USER, nickname + "，已清除个人资料并停用账号");
    }
}
