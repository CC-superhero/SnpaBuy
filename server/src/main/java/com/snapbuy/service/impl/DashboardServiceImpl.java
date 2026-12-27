package com.snapbuy.service.impl;

import com.snapbuy.dto.Views;
import com.snapbuy.entity.Product;
import com.snapbuy.entity.UserAccount;
import com.snapbuy.repository.InventoryRepository;
import com.snapbuy.repository.InventoryOrderRepository;
import com.snapbuy.repository.ProductRepository;
import com.snapbuy.repository.UserAccountRepository;
import com.snapbuy.service.CurrentUserService;
import com.snapbuy.service.DashboardService;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class DashboardServiceImpl implements DashboardService {
    private final CurrentUserService current;
    private final UserAccountRepository users;
    private final InventoryRepository inventory;
    private final ProductRepository products;
    private final InventoryOrderRepository orders;

    public DashboardServiceImpl(CurrentUserService current, UserAccountRepository users,
                                InventoryRepository inventory, ProductRepository products, InventoryOrderRepository orders) {
        this.current = current;
        this.users = users;
        this.inventory = inventory;
        this.products = products;
        this.orders = orders;
    }

    @Override
    public Views.Dashboard dashboard() {
        current.requireAdmin();
        List<UserAccount> people = users.selectList(null);
        List<Product> goods = products.selectList(null);
        BigDecimal points = people.stream().map(UserAccount::getPoints).reduce(BigDecimal.ZERO, BigDecimal::add);
        long live = goods.stream().filter(p -> p.isOnline() && p.getRemainingQuantity() > 0 && !p.getSaleStartAt().isAfter(LocalDateTime.now())).count();
        return new Views.Dashboard(people.size(), people.stream().filter(UserAccount::isBanned).count(), goods.size(), live,
                inventory.countByStatusNot("REMOVED"), points, orders.sumSimulatedPaid());
    }
}
