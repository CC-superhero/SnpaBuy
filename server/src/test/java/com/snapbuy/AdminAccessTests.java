package com.snapbuy;

import com.snapbuy.modules.auth.dto.AuthDtos;
import com.snapbuy.modules.system.entity.UserAccount;
import com.snapbuy.modules.system.mapper.UserAccountRepository;
import com.snapbuy.core.security.AdminAccess;
import com.snapbuy.modules.auth.service.SessionService;
import com.snapbuy.modules.auth.service.impl.AuthServiceImpl;
import com.snapbuy.modules.auth.service.AuthService;
import com.snapbuy.modules.resource.service.ImageStorageService;
import com.snapbuy.modules.auth.service.SmsVerificationService;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.util.Optional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AdminAccessTests {
    @Test
    void adminLoginRequiresConfiguredAddressOrSshTunnel() {
        AdminAccess access = new AdminAccess("192.0.2.1");
        assertThat(access.allows("ADMIN", "192.0.2.1")).isTrue();
        assertThat(access.allows("ADMIN", "127.0.0.1")).isTrue();
        assertThat(access.allows("ADMIN", null)).isFalse();
        assertThat(access.allows("ADMIN", "192.0.2.2")).isFalse();
        assertThat(access.allows("USER", "192.0.2.2")).isTrue();
        assertThat(new AdminAccess("").allows("ADMIN", null)).isTrue();
    }

    @Test
    void disallowedAdminCannotReceiveToken() {
        UserAccountRepository users = mock(UserAccountRepository.class);
        PasswordEncoder passwords = mock(PasswordEncoder.class);
        SessionService sessions = mock(SessionService.class);
        UserAccount account = new UserAccount();
        account.setRole("ADMIN");
        when(users.findByPhone("13800000000")).thenReturn(Optional.of(account));
        AuthService auth = new AuthServiceImpl(users, passwords, sessions, new AdminAccess("192.0.2.1"),
                mock(ImageStorageService.class), mock(SmsVerificationService.class), mock(com.snapbuy.modules.system.service.PermissionService.class));
        assertThatThrownBy(() -> auth.login(new AuthDtos.LoginRequest("13800000000", "secret"), "192.0.2.2"))
                .hasMessageContaining("授权网络");
        verifyNoInteractions(passwords, sessions);
    }
}
