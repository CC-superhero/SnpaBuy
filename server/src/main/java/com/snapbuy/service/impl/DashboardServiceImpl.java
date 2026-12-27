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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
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

    @Override
    public Views.DashboardAnalytics dashboardAnalytics() {
        current.requireAdmin();
        LocalDate today = LocalDate.now();
        LocalDate firstDay = today.minusDays(6);
        Map<LocalDate, Views.DashboardDay> totalsByDay = orders.dashboardDays(
                        firstDay.atStartOfDay(), today.plusDays(1).atStartOfDay())
                .stream().collect(Collectors.toMap(Views.DashboardDay::day, Function.identity()));
        List<Views.DashboardDay> lastSevenDays = IntStream.rangeClosed(0, 6)
                .mapToObj(offset -> {
                    LocalDate day = firstDay.plusDays(offset);
                    return totalsByDay.getOrDefault(day, new Views.DashboardDay(day, BigDecimal.ZERO, 0));
                }).toList();
        long totalUsers = users.selectCount(null);
        long bannedUsers = users.selectCount(Wrappers.<UserAccount>lambdaQuery().eq(UserAccount::isBanned, true));
        return new Views.DashboardAnalytics(lastSevenDays, orders.topUserSpending(),
                new Views.UserComposition(totalUsers, totalUsers - bannedUsers, bannedUsers));
    }
}
