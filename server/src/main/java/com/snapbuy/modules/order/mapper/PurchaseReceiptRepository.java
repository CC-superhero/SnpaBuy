package com.snapbuy.modules.order.mapper;

import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PurchaseReceiptRepository {
    @org.apache.ibatis.annotations.Select("""
        select id from trade_details where is_delete=0 and buyer_id=#{buyerId} and request_id=#{requestId}
        """)
    Optional<String> findByBuyerIdAndRequestId(String buyerId, String requestId);
}
