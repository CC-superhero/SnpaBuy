package com.snapbuy;

import com.snapbuy.modules.auth.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:snapbuylegacytest;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.sql.init.mode=always",
        "spring.sql.init.encoding=UTF-8",
        "spring.sql.init.schema-locations=classpath:legacy-user-schema.sql,classpath:schema.sql",
        "snapbuy.data-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "snapbuy.admin.phone=13800000000",
        "snapbuy.admin.password=SnapBuy@123"
})
class LegacyDatabaseMigrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired AuthService auth;

    @Test
    void startupMigratesEveryLegacyProfileField() {
        for (String column : new String[]{"full_name", "address", "bank_card", "wechat_code", "alipay_code", "avatar_url", "id_card"}) {
            String stored = jdbc.queryForObject("select " + column + " from user_accounts where id = 9001", String.class);
            assertThat(stored).startsWith("sb:v1:");
        }
        var user = auth.me("9001");
        assertThat(user.fullName()).isEqualTo("旧姓名");
        assertThat(user.address()).isEqualTo("旧地址");
        assertThat(user.bankCard()).isEqualTo("旧银行卡");
        assertThat(user.wechatCode()).isEqualTo("旧微信收款码");
        assertThat(user.alipayCode()).isEqualTo("旧支付宝收款码");
        assertThat(user.avatarUrl()).isEqualTo("旧头像");
        assertThat(user.idCard()).isEqualTo("旧身份证号");
    }
}
