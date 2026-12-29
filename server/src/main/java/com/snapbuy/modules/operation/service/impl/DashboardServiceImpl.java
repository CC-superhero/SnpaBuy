package com.snapbuy.modules.operation.service.impl;

import com.snapbuy.core.Codes.*;

import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.product.entity.Product;
import com.snapbuy.modules.warehouse.mapper.InventoryRepository;
import com.snapbuy.modules.order.mapper.InventoryOrderRepository;
import com.snapbuy.modules.operation.mapper.SpendingMapper;
import org.springframework.beans.factory.annotation.Value;
import com.snapbuy.modules.product.mapper.ProductRepository;
import com.snapbuy.modules.system.mapper.UserAccountRepository;
import com.snapbuy.modules.auth.service.CurrentUserService;
import com.snapbuy.modules.operation.service.DashboardService;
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

@Service
public class DashboardServiceImpl implements DashboardService {
    private final CurrentUserService current;
    private final UserAccountRepository users;
    private final InventoryRepository inventory;
    private final ProductRepository products;
    @Value("${snapbuy.spending.read:false}") private boolean readSpending;
    private final SpendingMapper spending;
    @Value("${snapbuy.spending.write:false}") private boolean writeSpending;
    private final InventoryOrderRepository orders;

    public DashboardServiceImpl(CurrentUserService current, UserAccountRepository users,
                                InventoryRepository inventory, ProductRepository products, InventoryOrderRepository orders, SpendingMapper spending) {
        this.current = current;
        this.users = users;
        this.inventory = inventory;
        this.products = products;
        this.orders = orders;
        this.spending = spending;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Views.Dashboard dashboard() {
        current.requireAdmin();
        var composition = users.composition();
        long live = products.selectCount(Wrappers.<Product>lambdaQuery().eq(Product::isOnline, true)
                .gt(Product::getRemainingQuantity, 0).le(Product::getSaleStartAt, LocalDateTime.now()));
        return new Views.Dashboard(composition.totalUsers(), composition.bannedUsers(), products.selectCount(null), live,
                inventory.countByStatusNot(StockState.REMOVED), users.totalPoints(), readSpending && writeSpending ? spending.total() : orders.sumSimulatedPaid());
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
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
        var ranking = (readSpending && writeSpending ? spending.ranking() : orders.topUserSpending()).stream().map(r -> new Views.UserSpending(r.userId(), r.nickname(),
                com.snapbuy.core.secure.utils.SecureUtil.contact(r.phone()), r.totalPaid())).toList();
        return new Views.DashboardAnalytics(lastSevenDays, ranking, users.composition());
    }
}
