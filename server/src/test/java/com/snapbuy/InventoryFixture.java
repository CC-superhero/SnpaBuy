package com.snapbuy;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import org.springframework.jdbc.core.JdbcTemplate;

final class InventoryFixture {
    private InventoryFixture() {}

    static String order(JdbcTemplate jdbc, String buyer) {
        String trade = IdWorker.getIdStr();
        String order = IdWorker.getIdStr();
        jdbc.update("""
                insert into trade_details(id,buyer_id,request_id,order_type,target_id,product_version_id,
                    quantity,unit_price,points_used,coupon_discount)
                select ?,?,?,1,id,current_version_id,1,100,0,0 from products where is_delete=0 limit 1
                """, trade,buyer,trade);
        jdbc.update("insert into inventory_orders(id,trade_id,buyer_id,quantity,simulated_paid) values(?,?,?,1,100)",
                order,trade,buyer);
        return order;
    }
}
