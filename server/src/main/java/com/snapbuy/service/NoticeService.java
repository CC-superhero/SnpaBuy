package com.snapbuy.service;

import com.snapbuy.dto.Views;
import com.snapbuy.entity.InventoryOrder;
import com.snapbuy.entity.Product;
import com.snapbuy.entity.PurchaseReceipt;
import java.util.List;

public interface NoticeService {
    List<Views.NoticeView> notices();

    void markNoticeRead(Long noticeId);

    void transferred(Long senderId, Long receiverId, String productName, int quantity);

    void sold(InventoryOrder order, String buyerName, ListingRewardService.Reward reward);

    void purchased(Product product, List<PurchaseReceipt> sales);
}
