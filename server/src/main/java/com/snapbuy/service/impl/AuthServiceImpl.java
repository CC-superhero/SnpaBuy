package com.snapbuy.service.impl;

import com.snapbuy.common.BusinessException;
import com.snapbuy.dto.AuthDtos;
import com.snapbuy.entity.UserAccount;
import com.snapbuy.repository.UserAccountRepository;
import com.snapbuy.security.AdminAccess;
import com.snapbuy.service.AuthService;
import com.snapbuy.service.ImageStorageService;
import com.snapbuy.service.JwtService;
import java.security.SecureRandom;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class AuthServiceImpl implements AuthService {
    private final UserAccountRepository users;
    private final PasswordEncoder passwords;
    private final JwtService jwt;
    private final AdminAccess adminAccess;
    private final ImageStorageService images;
    @Value("${snapbuy.verification-code:123456}") private String verificationCode;
    private final SecureRandom random = new SecureRandom();

    public AuthServiceImpl(UserAccountRepository users, PasswordEncoder passwords, JwtService jwt, AdminAccess adminAccess, ImageStorageService images) {
        this.images = images;
        this.users = users; this.passwords = passwords; this.jwt = jwt;
        this.adminAccess = adminAccess;
    }

    @Override
    public Map<String, String> verificationCode() { return Map.of("developmentCode", verificationCode); }

    @Override
    @Transactional
    public AuthDtos.AuthResult register(AuthDtos.RegisterRequest input) {
        return register(input, Map.of());
    }

    @Override
    @Transactional
    public AuthDtos.AuthResult register(AuthDtos.RegisterRequest input, Map<String, MultipartFile> files) {
        if (!verificationCode.equals(input.verificationCode())) throw new BusinessException("验证码不正确");
        if (input.password().length() < 6) throw new BusinessException("密码至少需要 6 位");
        if (input.nickname().length() > 64 || !input.nickname().matches("[\\p{IsHan}]+"))
            throw new BusinessException("昵称必须包含汉字");
        if (users.findByPhone(input.phone()).isPresent()) throw new BusinessException("该手机号已注册");
        UserAccount inviter = users.findByInviteCode(input.inviteCode()).orElseThrow(() -> new BusinessException("邀请码不存在"));
        if (inviter.isBanned() || inviter.isDeleted()) throw new BusinessException("邀请人账号已封禁，无法使用该邀请码");
        UserAccount user = new UserAccount();
        user.setPhone(input.phone()); user.setPasswordHash(passwords.encode(input.password()));
        user.setNickname(input.nickname()); user.setInviterId(inviter.getId());
        user.setInviteCode(generateInviteCode());
        user.setFullName(input.fullName()); user.setAddress(input.address()); user.setBankCard(input.bankCard());
        user.setIdCard(input.idCard());
        user = users.save(user);
        images.updateProfile(user, files, input.avatarUrl(), input.wechatCode(), input.alipayCode());
        users.updateById(user);
        return result(user);
    }

    @Override
    public AuthDtos.AuthResult login(AuthDtos.LoginRequest input, String clientIp) {
        UserAccount user = users.findByPhone(input.phone()).orElseThrow(() -> new BusinessException("手机号或密码错误"));
        if (!adminAccess.allows(user.getRole(), clientIp))
            throw new BusinessException("请通过授权网络或 SSH 隧道登录后台", HttpStatus.FORBIDDEN);
        if (user.isDeleted()) throw new BusinessException("账号已注销，无法登录", HttpStatus.FORBIDDEN);
        if (user.isBanned()) throw new BusinessException("账号已封禁，请联系管理员", HttpStatus.FORBIDDEN);
        if (!passwords.matches(input.password(), user.getPasswordHash())) throw new BusinessException("手机号或密码错误");
        return result(user);
    }

    @Override
    public AuthDtos.UserView me(Long id) {
        UserAccount user = users.findById(id).orElseThrow(() -> new BusinessException("账号不存在"));
        return AuthDtos.UserView.from(user);
    }

    private AuthDtos.AuthResult result(UserAccount user) { return new AuthDtos.AuthResult(jwt.issue(user.getId()), AuthDtos.UserView.from(user)); }

    private String generateInviteCode() {
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        for (int i = 0; i < 20; i++) {
            StringBuilder code = new StringBuilder(8);
            for (int j = 0; j < 8; j++) code.append(chars.charAt(random.nextInt(chars.length())));
            if (users.findByInviteCode(code.toString()).isEmpty()) return code.toString();
        }
        throw new BusinessException("暂时无法生成邀请码，请重试");
    }
}
