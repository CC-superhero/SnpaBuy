package com.snapbuy.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.snapbuy.entity.PurchaseReceipt;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PurchaseReceiptRepository extends EntityRepository<PurchaseReceipt> {
    default Optional<PurchaseReceipt> findByBuyerIdAndRequestId(Long buyerId, String requestId) {
        return Optional.ofNullable(selectOne(Wrappers.<PurchaseReceipt>lambdaQuery().eq(PurchaseReceipt::getBuyerId, buyerId)
                .eq(PurchaseReceipt::getRequestId, requestId)));
    }
}
