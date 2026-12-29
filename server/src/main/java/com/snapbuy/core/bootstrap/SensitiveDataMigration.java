package com.snapbuy.core.bootstrap;

import com.snapbuy.core.security.SensitiveDataCipher;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import com.snapbuy.modules.system.mapper.ProfileMigrationMapper;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SensitiveDataMigration implements ApplicationRunner {
    private final ProfileMigrationMapper mapper;
    private final SensitiveDataCipher cipher;

    public SensitiveDataMigration(ProfileMigrationMapper mapper, SensitiveDataCipher cipher) {
        this.mapper = mapper; this.cipher = cipher;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) { migrate(); }

    @Transactional
    public void migrate() {
        for (var row : mapper.rawProfiles()) {
            Map<String, String> changes = new LinkedHashMap<>();
            check(changes, "fullName", row.getFullName());
            check(changes, "address", row.getAddress());
            check(changes, "bankCard", row.getBankCard());
            check(changes, "wechatCode", row.getWechatCode());
            check(changes, "alipayCode", row.getAlipayCode());
            check(changes, "avatarUrl", row.getAvatarUrl());
            check(changes, "idCard", row.getIdCard());
            if (!changes.isEmpty()) mapper.migrate(row.getId(), changes);
        }
    }

    private void check(Map<String, String> changes, String field, String value) {
        if (value == null) return;
        if (cipher.isEncrypted(value)) cipher.decrypt(value);
        else changes.put(field, cipher.encrypt(value));
    }
}
