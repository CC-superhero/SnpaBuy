package com.snapbuy;

import com.snapbuy.entity.InventoryItem;
import com.snapbuy.repository.BusinessConfigRepository;
import com.snapbuy.repository.InventoryRepository;
import com.snapbuy.service.DataInitializer;
import com.snapbuy.service.InventoryOrderMigration;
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
    @Autowired InventoryOrderMigration migration;
    @Autowired JdbcTemplate jdbc;

    @Test
    void upgradesOldInventoryAndPreservesRecordedTransfersOnRestart() throws Exception {
        jdbc.execute("alter table inventory_items drop column source_type");
        jdbc.update("""
                insert into inventory_orders (id, order_type, buyer_id, inventory_id, product_name, quantity,
                    amount, points_discount, coupon_discount, simulated_paid, created_at)
                values (501, 'FLASH_SALE', 901, 601, '耳机', 2, 20, 0, 0, 20, current_timestamp)
                """);
        jdbc.update("""
                insert into inventory_items (id, owner_id, order_id, product_name, purchase_price, quantity,
                    status, online, created_at)
                values (601, 901, 501, '耳机', 10, 1, 'OWNED', false, current_timestamp),
                       (602, 902, 501, '耳机', 10, 1, 'OWNED', false, current_timestamp)
                """);
        migration.run(null);
        assertThat(inventory.selectById(601L).getSourceType()).isEqualTo("FLASH_SALE");
        assertThat(inventory.selectById(602L).getSourceType()).isEqualTo("TRANSFER");
        jdbc.update("update inventory_items set owner_id = 901 where id = 602");
        migration.run(null);
        assertThat(inventory.selectById(602L).getSourceType()).isEqualTo("TRANSFER");
    }

    @Test
    void startupReturnsPreviouslyListedItemsToTheirOwners() {
        InventoryItem item = new InventoryItem();
        item.setOwnerId(9876L);
        item.setProductName("旧上架商品");
        item.setPurchasePrice(new BigDecimal("100.00"));
        item.setListingPrice(new BigDecimal("120.00"));
        item.setStatus("LISTED");
        item.setListedAt(LocalDateTime.now());
        item.setOnline(false);
        item = inventory.save(item);
        configs.deleteById("legacyUserListingsReturned");

        initializer.run();

        InventoryItem returned = inventory.findById(item.getId()).orElseThrow();
        assertThat(returned.getOwnerId()).isEqualTo(9876L);
        assertThat(returned.getStatus()).isEqualTo("OWNED");
        assertThat(returned.getListingPrice()).isNull();
        assertThat(returned.getListedAt()).isNull();
        assertThat(returned.isOnline()).isTrue();

        returned.setStatus("LISTED");
        returned.setListingPrice(new BigDecimal("130.00"));
        inventory.save(returned);
        initializer.run();

        InventoryItem administratorListing = inventory.findById(item.getId()).orElseThrow();
        assertThat(administratorListing.getStatus()).isEqualTo("LISTED");
        assertThat(administratorListing.getListingPrice()).isEqualByComparingTo("130.00");
    }
}
