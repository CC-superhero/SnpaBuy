package com.snapbuy.modules.notice.service.impl;

import com.snapbuy.common.BusinessException;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.order.entity.InventoryOrder;
import com.snapbuy.modules.notice.entity.Notice;
import com.snapbuy.modules.product.entity.Product;
import com.snapbuy.modules.order.entity.PurchaseReceipt;
import com.snapbuy.modules.notice.mapper.NoticeRepository;
import com.snapbuy.modules.trade.mapper.PurchaseBatchRepository;
import com.snapbuy.modules.auth.service.CurrentUserService;
import com.snapbuy.modules.benefit.service.ListingRewardService;
import com.snapbuy.modules.notice.service.NoticeService;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NoticeServiceImpl implements NoticeService {
    private final CurrentUserService current;
    private final NoticeRepository notices;
    private final PurchaseBatchRepository writer;

    public NoticeServiceImpl(CurrentUserService current, NoticeRepository notices,
                             PurchaseBatchRepository writer) {
        this.current = current;
        this.notices = notices;
        this.writer = writer;
    }

    @Override
    public List<Views.NoticeView> notices() {
        return notices.findByOwnerIdOrderByCreatedAtDesc(current.current().getId()).stream()
                .map(n -> new Views.NoticeView(n.getId(), n.getTitle(), n.getContent(), n.isRead(), n.getCreatedAt())).toList();
    }

    @Override
    @Transactional
    public void markNoticeRead(String noticeId) {
        Notice notice = notices.findByIdAndOwnerId(noticeId, current.current().getId())
                .orElseThrow(() -> new BusinessException("站内信不存在"));
        notice.setRead(true);
        notices.updateById(notice);
    }

    private void send(String ownerId, String title, String content) {
        Notice notice = new Notice(); notice.setOwnerId(ownerId); notice.setTitle(title); notice.setContent(content); notices.insert(notice);
    }

    @Override
    public void transferred(String senderId, String receiverId, String productName, int quantity) {
        String goods = quantity + " 件「" + productName + "」";
        send(senderId, "库存已转出", goods + "已由管理员转出。");
        send(receiverId, "收到库存", goods + "已转入你的仓库。");
    }

    @Override
    public void sold(InventoryOrder order, String buyerName, ListingRewardService.Reward reward) {
        String goods = order.getQuantity() + " 件「" + order.getProductName() + "」";
        String bonus = "";
        if (reward != null) {
            String amount = reward.points() ? reward.amount().stripTrailingZeros().toPlainString() + " 积分"
                    : "¥" + reward.amount().toPlainString() + " 优惠券";
            bonus = "，首次售出奖励已发放 " + amount;
        }
        send(order.getSellerId(), "上架商品已售出", buyerName + " 已模拟确认购买 " + goods + bonus + "。");
        send(order.getBuyerId(), "购买完成", goods + "已转入你的已购买仓库。");
    }

    @Override
    public void purchased(Product product, List<PurchaseReceipt> sales) {
        writer.insertNotices(sales.stream().map(order -> {
            Notice notice = new Notice();
            notice.setOwnerId(order.getBuyerId());
            notice.setTitle("抢购成功");
            notice.setContent(order.getQuantity() + " 件「" + product.getName() + "」已存入你的仓库，模拟实付 ¥" + order.getPaidAmount().toPlainString() + "。");
            return notice;
        }).toList());
    }
}
