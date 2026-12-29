package com.snapbuy;

import com.snapbuy.common.BusinessException;
import com.snapbuy.modules.auth.dto.AuthDtos;
import com.snapbuy.modules.system.mapper.UserAccountRepository;
import com.snapbuy.core.security.SensitiveDataCipher;
import com.snapbuy.modules.auth.service.AuthService;
import com.snapbuy.modules.auth.service.AccountAccessService;
import com.snapbuy.core.bootstrap.SensitiveDataMigration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:snapbuytest;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "snapbuy.data-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "snapbuy.admin.phone=13800000000",
        "snapbuy.admin.password=SnapBuy@123"
})
class AuthFlowTests {
    @Autowired AuthService auth;
    @Autowired AccountAccessService access;
    @Autowired UserAccountRepository users;
    @Autowired JdbcTemplate jdbc;
    @Autowired SensitiveDataMigration migration;
    @Autowired SensitiveDataCipher cipher;

    @Test
    void phoneIsUniqueButChineseNicknameCanRepeatAndInviteIsLinked() {
        var first = auth.register(new AuthDtos.RegisterRequest("13911111111", "123456", "secret1", "同名用户", "SNAPADMIN", null, null, null, null, null, null, null));
        var second = auth.register(new AuthDtos.RegisterRequest("13922222222", "123456", "secret2", "同名用户", "SNAPADMIN", null, null, null, null, null, null, null));

        assertThat(first.user().id()).isNotEqualTo(second.user().id());
        assertThat(first.user().nickname()).isEqualTo(second.user().nickname());
        assertThat(first.user().inviteCode()).isNotEqualTo(second.user().inviteCode());
        assertThat(users.findByPhone("13911111111").orElseThrow().getInviterId()).isEqualTo(users.findByPhone("13800000000").orElseThrow().getId());
    }

    @Test
    void concurrentChecksKeepAdminAndBuyerSeparateAndUseFreshAccountState() throws Exception {
        var buyer = auth.register(new AuthDtos.RegisterRequest("13977777779", "123456", "secret7", "并发买家",
                "SNAPADMIN", null, null, null, null, null, null, null)).user();
        var adminId = buyer.inviterId();
        var pool = java.util.concurrent.Executors.newFixedThreadPool(16);
        try {
            for (boolean banned : new boolean[]{false, true}) {
                jdbc.update("update user_accounts set status=? where id=?", banned ? 2 : 1, buyer.id());
                var start = new java.util.concurrent.CountDownLatch(1);
                var calls = java.util.stream.IntStream.range(0, 64).mapToObj(i -> pool.submit(() -> {
                    start.await();
                    return access.activeRole(i % 2 == 0 ? adminId : buyer.id()).orElse("NONE");
                })).toList();
                start.countDown();
                for (int i = 0; i < calls.size(); i++) {
                    assertThat(calls.get(i).get(10, java.util.concurrent.TimeUnit.SECONDS))
                            .isEqualTo(i % 2 == 0 ? "ADMIN" : banned ? "NONE" : "USER");
                }
            }
        } finally { pool.shutdownNow(); }
    }

    @Test
    void invalidVerificationCodeIsRejected() {
        assertThatThrownBy(() -> auth.register(new AuthDtos.RegisterRequest("13933333333", "000000", "secret1", "测试用户", "SNAPADMIN", null, null, null, null, null, null, null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("验证码");
    }

    @Test
    void sensitiveProfileFieldsAreEncryptedInDatabaseAndReadableThroughApiModel() {
        var first = auth.register(new AuthDtos.RegisterRequest("13955555555", "123456", "secret1", "加密用户", "SNAPADMIN",
                "王小明", "上海市测试路", "622200001234", "https://example.test/wechat", "https://example.test/alipay",
                "https://example.test/avatar", "310000199001010000"));
        var second = auth.register(new AuthDtos.RegisterRequest("13966666666", "123456", "secret1", "加密用户", "SNAPADMIN",
                "王小明", null, null, null, null, null, null));

        for (String column : new String[]{"full_name", "address", "bank_card", "wechat_code", "alipay_code", "avatar_url", "id_card"}) {
            String stored = jdbc.queryForObject("select " + column + " from user_accounts where id = ?", String.class, first.user().id());
            assertThat(stored).startsWith("sb:v1:");
            assertThat(stored).doesNotContain("王小明", "上海", "622200001234", "example.test", "310000199001010000");
        }
        String firstName = jdbc.queryForObject("select full_name from user_accounts where id = ?", String.class, first.user().id());
        String secondName = jdbc.queryForObject("select full_name from user_accounts where id = ?", String.class, second.user().id());
        assertThat(firstName).isNotEqualTo(secondName);
        assertThat(auth.me(first.user().id()).fullName()).isEqualTo("王小明");
        assertThat(auth.me(first.user().id()).bankCard()).isEqualTo("622200001234");
        assertThat(auth.me(first.user().id()).idCard()).isEqualTo("310000199001010000");
    }

    @Test
    void migrationEncryptsLegacyPlaintextBeforeEntityReads() throws Exception {
        var user = auth.register(new AuthDtos.RegisterRequest("13977777777", "123456", "secret1", "迁移用户", "SNAPADMIN",
                null, null, null, null, null, null, null));
        jdbc.update("update user_accounts set bank_card = ? where id = ?", "legacy-bank-card", user.user().id());

        migration.run(new DefaultApplicationArguments(new String[0]));

        String stored = jdbc.queryForObject("select bank_card from user_accounts where id = ?", String.class, user.user().id());
        assertThat(stored).startsWith("sb:v1:");
        assertThat(cipher.decrypt(stored)).isEqualTo("legacy-bank-card");
        assertThat(auth.me(user.user().id()).bankCard()).isEqualTo("legacy-bank-card");
    }
}
