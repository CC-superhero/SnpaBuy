package com.snapbuy;

import com.snapbuy.core.Codes.*;

import com.snapbuy.modules.warehouse.entity.InventoryItem;
import com.snapbuy.modules.operation.mapper.BusinessConfigRepository;
import com.snapbuy.modules.warehouse.mapper.InventoryRepository;
import com.snapbuy.core.bootstrap.DataInitializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:snapbuylistingmigrationtest;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "snapbuy.data-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "snapbuy.admin.phone=13800000000",
        "snapbuy.admin.password=SnapBuy@123"
})
class InventoryListingMigrationTests {
    @Autowired InventoryRepository inventory;
    @Autowired BusinessConfigRepository configs;
    @Autowired DataInitializer initializer;
    @Autowired JdbcTemplate jdbc;

    @Test
    void refusesCrossProductVersion() {
        var product = jdbc.queryForMap("select id,current_version_id from products limit 1");
        var other = jdbc.queryForObject("select id from products where id<>? limit 1",String.class,product.get("ID"));
        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                jdbc.update("update products set current_version_id=? where id=?",product.get("CURRENT_VERSION_ID"),other))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    @Test
    void restartPreservesListingsAndAdminChanges() {
        String orderId = InventoryFixture.order(jdbc, "9876");
        InventoryItem item = new InventoryItem();
        item.setOrderId(orderId);
        item.setSourceType(Origin.TRANSFER);
        item.setOwnerId("9876");
        item.setProductName("旧上架商品");
        item.setPurchasePrice(new BigDecimal("100.00"));
        item = inventory.save(item);
        String batch = item.getBatchId();
        item.setId(null);
        item.setListingPrice(new BigDecimal("120.00"));
        item.setStatus(StockState.LISTED);
        item.setListedAt(LocalDateTime.now());
        item.setOnline(false);
        item = inventory.save(item);

        initializer.run();

        InventoryItem returned = inventory.findById(item.getId()).orElseThrow();
        assertThat(returned.getSourceType()).isEqualTo(Origin.TRANSFER);
        assertThat(returned.getOwnerId()).isEqualTo("9876");
        assertThat(returned.getBatchId()).isEqualTo(batch);
        assertThat(returned.getStatus()).isEqualTo(StockState.LISTED);
        assertThat(returned.getListingPrice()).isEqualByComparingTo("120.00");
        assertThat(returned.getListedAt()).isNotNull();
        assertThat(returned.isOnline()).isFalse();

        returned.setStatus(StockState.LISTED);
        returned.setListingPrice(new BigDecimal("130.00"));
        inventory.save(returned);
        initializer.run();

        InventoryItem administratorListing = inventory.findById(item.getId()).orElseThrow();
        assertThat(administratorListing.getStatus()).isEqualTo(StockState.LISTED);
        assertThat(administratorListing.getListingPrice()).isEqualByComparingTo("130.00");
    }
}
