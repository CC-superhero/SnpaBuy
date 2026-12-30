package com.snapbuy.core.bootstrap;

import com.snapbuy.modules.system.service.PermissionService;

import com.snapbuy.modules.operation.entity.BusinessConfig;
import com.snapbuy.modules.product.entity.Product;
import com.snapbuy.modules.system.entity.UserAccount;
import com.snapbuy.modules.operation.mapper.BusinessConfigRepository;
import com.snapbuy.modules.product.mapper.ProductRepository;
import com.snapbuy.modules.system.mapper.UserAccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Component
public class DataInitializer implements CommandLineRunner {
    private final UserAccountRepository users;
    private final ProductRepository products;
    private final BusinessConfigRepository configs;
    private final PermissionService permissions;
    private final PasswordEncoder passwords;
    @Value("${snapbuy.admin.phone}") private String adminPhone;
    @Value("${snapbuy.admin.password}") private String adminPassword;
    @Value("${snapbuy.admin.nickname}") private String adminNickname;

    public DataInitializer(UserAccountRepository users, ProductRepository products,
                           BusinessConfigRepository configs, PasswordEncoder passwords, PermissionService permissions) {
        this.permissions = permissions;
        this.users = users; this.products = products; this.configs = configs; this.passwords = passwords;
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public void run(String... args) {
        if (adminPassword.isBlank()) throw new IllegalStateException("请在 YML 中填写 snapbuy.admin.password");
        if (users.selectCount(null) != 0 || configs.selectCount(null) != 0) return;
        UserAccount admin = new UserAccount();
        admin.setPhone(adminPhone);
        admin.setPasswordHash(passwords.encode(adminPassword));
        admin.setNickname(adminNickname);
        admin.setInviteCode("SNAPADMIN");
        admin.setRole("ADMIN");
        users.insert(admin);
        permissions.initialize(admin.getId());
        saveConfig("purchasePointsPerYuan", "10");
        saveConfig("invitePointsPerYuan", "0.01");
        saveConfig("couponAmount", "50");
        if (products.selectCount(null) == 0) {
            addProduct("轻盈降噪蓝牙耳机", "/images/earbuds.svg", "通勤与运动都适合，限时开抢。", "299.00", 40, LocalDateTime.now().minusMinutes(10));
            addProduct("复古便携音箱", "/images/speaker.svg", "小巧机身，清晰立体声。", "459.00", 24, LocalDateTime.now().plusHours(2));
            addProduct("城市轻行双肩包", "/images/backpack.svg", "轻量防泼水，多仓收纳。", "699.00", 18, LocalDateTime.now().plusDays(1));
        }
    }

    private void saveConfig(String key, String value) { if (configs.findById(key).isEmpty()) configs.insert(new BusinessConfig(key, value)); }

    private void addProduct(String name, String image, String description, String price, int quantity, LocalDateTime start) {
        Product p = new Product(); p.setName(name); p.setImageUrl(image); p.setDescription(description);
        p.setPrice(new BigDecimal(price)); p.setTotalQuantity(quantity); p.setRemainingQuantity(quantity); p.setSaleStartAt(start);
        products.save(p);
    }
}
