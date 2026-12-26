package com.snapbuy.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.snapbuy.entity.InventoryOrder;
import com.snapbuy.repository.InventoryOrderRepository;
import com.snapbuy.repository.InventoryRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Locale;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class InventoryOrderMigration implements ApplicationRunner {
    private final DataSource dataSource;
    private final JdbcTemplate jdbc;
    private final InventoryRepository inventory;
    private final InventoryOrderRepository orders;

    public InventoryOrderMigration(DataSource dataSource, JdbcTemplate jdbc, InventoryRepository inventory,
                                   InventoryOrderRepository orders) {
        this.dataSource = dataSource; this.jdbc = jdbc; this.inventory = inventory; this.orders = orders;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws SQLException {
        if (!hasOrderIdColumn()) jdbc.execute("alter table inventory_items add column order_id bigint");
        if (!hasColumn("source_type")) jdbc.execute("alter table inventory_items add column source_type varchar(24)");
        if (!hasColumn("listing_reward_type")) jdbc.execute("alter table inventory_items add column listing_reward_type varchar(16)");
        if (!hasColumn("listing_reward_granted")) jdbc.execute("alter table inventory_items add column listing_reward_granted boolean not null default false");
        var missing = inventory.selectList(Wrappers.<com.snapbuy.entity.InventoryItem>lambdaQuery()
                .isNull(com.snapbuy.entity.InventoryItem::getOrderId));
        for (var item : missing) {
            InventoryOrder order = new InventoryOrder();
            order.setId(IdWorker.getId()); order.setOrderType("LEGACY"); order.setBuyerId(item.getOwnerId());
            order.setInventoryId(item.getId()); order.setProductId(item.getProductId());
            order.setProductName(item.getProductName()); order.setImageUrl(item.getImageUrl());
            order.setQuantity(item.getQuantity());
            BigDecimal amount = item.getPurchasePrice().multiply(BigDecimal.valueOf(item.getQuantity()));
            order.setAmount(amount); order.setSimulatedPaid(amount); order.setCreatedAt(item.getCreatedAt());
            orders.insert(order);
            item.setOrderId(order.getId()); inventory.updateById(item);
        }
        inventory.backfillSources();
    }

    private boolean hasOrderIdColumn() throws SQLException {
        return hasColumn("order_id");
    }

    private boolean hasColumn(String name) throws SQLException {
        try (var connection = dataSource.getConnection()) {
            var metadata = connection.getMetaData();
            for (String table : new String[]{"inventory_items", "INVENTORY_ITEMS"}) {
                try (var columns = metadata.getColumns(connection.getCatalog(), null, table, null)) {
                    while (columns.next()) if (name.equals(columns.getString("COLUMN_NAME").toLowerCase(Locale.ROOT))) return true;
                }
            }
            return false;
        }
    }
}
