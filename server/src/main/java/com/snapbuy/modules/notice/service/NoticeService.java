package com.snapbuy.modules.notice.service;

import com.snapbuy.modules.benefit.service.ListingRewardService;

import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.order.entity.InventoryOrder;
import com.snapbuy.modules.product.entity.Product;
import com.snapbuy.modules.order.entity.PurchaseReceipt;
import java.util.List;

public interface NoticeService {
    List<Views.NoticeView> notices();

    void markNoticeRead(String noticeId);

    void transferred(String senderId, String receiverId, String productName, int quantity);

    void sold(InventoryOrder order, String buyerName, ListingRewardService.Reward reward);

    void purchased(Product product, List<PurchaseReceipt> sales);
}
