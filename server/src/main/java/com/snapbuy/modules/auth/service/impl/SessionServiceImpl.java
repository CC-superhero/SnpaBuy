package com.snapbuy.modules.auth.service.impl;

import com.snapbuy.modules.auth.entity.AuthSession;
import com.snapbuy.modules.auth.AccessEvents;
import com.snapbuy.modules.auth.entity.LoginLog;
import com.snapbuy.modules.auth.mapper.AuthSessionRepository;
import com.snapbuy.modules.auth.mapper.LoginLogRepository;
import com.snapbuy.modules.auth.service.CurrentUserService;
import com.snapbuy.modules.auth.service.SessionService;
import com.snapbuy.modules.operation.service.OperationLogService;
import com.snapbuy.modules.system.entity.UserAccount;
import com.snapbuy.modules.system.mapper.UserAccountRepository;
import com.snapbuy.modules.system.service.PermissionService;

import com.snapbuy.core.Codes.AuditAction;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.snapbuy.common.BusinessException;
import com.snapbuy.core.secure.utils.SecureUtil;
import com.snapbuy.modules.auth.dto.AuthDtos.*;
import com.snapbuy.core.security.AdminAccess;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SessionServiceImpl implements SessionService {
    private final SecureRandom random = new SecureRandom();
    private final AuthSessionRepository sessions;
    private final UserAccountRepository users;
    private final CurrentUserService current;
    private final PermissionService permissions;
    private final AdminAccess network;
    private final LoginLogRepository loginLogs;
    private final OperationLogService operations;
    private final AccessEvents events;
    @Value("${snapbuy.session.access-minutes}") private int minutes;
    @Value("${snapbuy.session.refresh-hours}") private int hours;

    public SessionServiceImpl(AuthSessionRepository sessions, UserAccountRepository users, CurrentUserService current,
                              AdminAccess network, LoginLogRepository loginLogs, OperationLogService operations, PermissionService permissions,
                              AccessEvents events) {
        this.events = events;
        this.permissions = permissions;
        this.sessions = sessions;
        this.users = users;
        this.current = current;
        this.network = network;
        this.loginLogs = loginLogs;
        this.operations = operations;
    }

    private String token() {
        byte[] value = new byte[32];
        random.nextBytes(value);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    private static String digest(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private Access access(UserAccount user) {
        var access = permissions.resolve(user.getId());
        if (!access.userAccess() && !access.adminAccess())
            throw new BusinessException("账号未开通可用终端，请联系管理员", HttpStatus.FORBIDDEN);
        return access;
    }

    private BusinessException expired() {
        return new BusinessException("登录已失效，请重新登录", HttpStatus.UNAUTHORIZED);
    }

    @Override
    public Context context() {
        var user = current.current();
        return new Context(UserView.from(user), access(user));
    }

    @Override
    public String parseUserId(String token) {
        return token.length() == 43 ? sessions.active(digest(token), LocalDateTime.now(ZoneOffset.UTC)) : null;
    }

    @Override
    @Transactional
    public AuthResult issue(UserAccount account) {
        var user = current.requireActive(users.lockById(account.getId()).orElse(null));
        if (!user.getPasswordHash().equals(account.getPasswordHash()) || !user.getPhone().equals(account.getPhone()))
            throw expired();
        AuthSession row = new AuthSession();
        row.userId = user.getId();
        row.refreshExpiresAt = LocalDateTime.now(ZoneOffset.UTC).plusHours(hours);
        var result = mint(user, row, null);
        log(user, 1);
        return result;
    }

    @Override
    @Transactional
    public AuthResult refresh(String refresh, String ip) {
        String old = digest(refresh);
        AuthSession row = sessions.selectOne(Wrappers.<AuthSession>query().eq("refresh_digest", old).isNull("revoked_at"));
        if (row == null) throw expired();
        var user = current.requireActive(users.lockById(row.userId).orElse(null));
        if (!network.allows(access(user).backend() ? "ADMIN" : user.getRole(), ip)) throw new BusinessException("请通过授权网络登录", HttpStatus.FORBIDDEN);
        return mint(user, row, old);
    }

    private AuthResult mint(UserAccount user, AuthSession row, String old) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        String token = token(), refresh = token();
        row.accessDigest = digest(token);
        row.refreshDigest = digest(refresh);
        row.accessExpiresAt = now.plusMinutes(minutes);
        if (row.accessExpiresAt.isAfter(row.refreshExpiresAt)) row.accessExpiresAt = row.refreshExpiresAt;
        if (old == null) sessions.insert(row);
        else if (sessions.rotate(row, old, now) != 1) throw expired();
        return new AuthResult(token, UserView.from(user), refresh,
                row.accessExpiresAt.toInstant(ZoneOffset.UTC).toEpochMilli(),
                row.refreshExpiresAt.toInstant(ZoneOffset.UTC).toEpochMilli(), access(user));
    }

    @Override
    @Transactional
    public void logout(String header) {
        if (header == null || !header.startsWith("Bearer ")) return;
        String hash = digest(header.substring(7));
        var row = sessions.selectOne(Wrappers.<AuthSession>query().eq("access_digest", hash).isNull("revoked_at"));
        if (row != null && sessions.revoke(row.userId, hash, row.userId) > 0)
            users.findById(row.userId).ifPresent(user -> log(user, 2));
    }

    @Override
    public int revokeAll(String id) {
        int count = sessions.revoke(id, null, SecureUtil.getUserId());
        if (count > 0) events.userChanged(id);
        return count;
    }

    @Override
    @Transactional
    public int revoke(Revoke request) {
        var actor = current.requireAdmin();
        var target = users.lockById(request.userId()).orElseThrow(() -> new BusinessException("用户不存在"));
        int count = revokeAll(target.getId());
        log(target, 4);
        operations.log(actor, target.getId(), AuditAction.REVOKE, target.getNickname() + "：" + request.reason());
        return count;
    }

    private void log(UserAccount user, int event) {
        var row = new LoginLog();
        row.event = event;
        row.result = 1;
        row.userId = user.getId();
        row.accountMask = user.getPhone().replaceAll("^(.{3}).*(.{4})$", "$1****$2");
        row.traceId = org.slf4j.MDC.get("traceId");
        if (org.springframework.web.context.request.RequestContextHolder.getRequestAttributes()
                instanceof org.springframework.web.context.request.ServletRequestAttributes attrs) {
            var http = attrs.getRequest();
            String ip = http.getHeader("X-Real-IP");
            row.ip = ip != null && ip.matches("[0-9a-fA-F:.]{1,45}") ? ip : http.getRemoteAddr();
        }
        loginLogs.insert(row);
    }
}
