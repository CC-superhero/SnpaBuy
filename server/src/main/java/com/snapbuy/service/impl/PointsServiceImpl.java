package com.snapbuy.service.impl;

import com.snapbuy.common.BusinessException;
import com.snapbuy.dto.AuthDtos;
import com.snapbuy.dto.Requests;
import com.snapbuy.dto.Views;
import com.snapbuy.entity.PointsLedger;
import com.snapbuy.entity.Product;
import com.snapbuy.entity.UserAccount;
import com.snapbuy.repository.PointsLedgerRepository;
import com.snapbuy.repository.PurchaseBatchRepository;
import com.snapbuy.repository.UserAccountRepository;
import com.snapbuy.service.ConfigService;
import com.snapbuy.service.CurrentUserService;
import com.snapbuy.service.OperationLogService;
import com.snapbuy.service.PointsService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PointsServiceImpl implements PointsService {
    private final CurrentUserService current;
    private final UserAccountRepository users;
    private final PointsLedgerRepository ledger;
    private final OperationLogService logs;
    private final ConfigService config;
    private final PurchaseBatchRepository writer;

    public PointsServiceImpl(CurrentUserService current, UserAccountRepository users,
                             PointsLedgerRepository ledger, OperationLogService logs, ConfigService config,
                             PurchaseBatchRepository writer) {
        this.current = current;
        this.users = users;
        this.ledger = ledger;
        this.logs = logs;
        this.config = config;
        this.writer = writer;
    }

    @Override
    public List<Views.LedgerView> ledger() {
        return ledger.findByOwnerIdOrderByCreatedAtDesc(current.current().getId()).stream()
                .map(p -> new Views.LedgerView(p.getId(), p.getChangeAmount(), p.getChangeType(), p.getMemo(), p.getCreatedAt())).toList();
    }

    @Override
    @Transactional
    public AuthDtos.UserView grantPoints(Long userId, Requests.Grant request) {
        UserAccount actor = current.requireAdmin();
        if (request.amount() == null || request.amount().signum() <= 0) throw new BusinessException("积分数量需大于零");
        UserAccount target = users.lockById(userId).orElseThrow(() -> new BusinessException("用户不存在"));
        if (target.isDeleted()) throw new BusinessException("已注销账号不能接收积分");
        target.setPoints(target.getPoints().add(request.amount()));
        PointsLedger row = new PointsLedger(); row.setOwnerId(userId); row.setChangeAmount(request.amount());
        row.setChangeType("ADMIN_GRANT"); row.setMemo(request.memo() == null ? "管理员发放" : request.memo()); ledger.insert(row);
        users.updateById(target);
        logs.log(actor, userId, "发放积分", target.getNickname() + "，增加 " + request.amount() + " 积分");
        return AuthDtos.UserView.from(target);
    }

    @Override
    public BigDecimal rewardListing(UserAccount seller, BigDecimal fee, String productName) {
        BigDecimal award = fee.multiply(config.settings().purchasePointsPerYuan()).setScale(2, RoundingMode.HALF_UP);
        seller.setPoints(seller.getPoints().add(award));
        users.updateById(seller);
        PointsLedger entry = new PointsLedger();
        entry.setOwnerId(seller.getId());
        entry.setChangeAmount(award);
        entry.setChangeType("LISTING_SALE_REWARD");
        entry.setMemo("闲置商品售出奖励：" + productName);
        ledger.insert(entry);
        return award;
    }

    @Override
    public BigDecimal discount(UserAccount buyer, BigDecimal pointsToUse) {
        if (pointsToUse.signum() < 0 || pointsToUse.compareTo(buyer.getPoints()) > 0) throw new BusinessException("可用积分不足");
        if (pointsToUse.stripTrailingZeros().scale() > 2) throw new BusinessException("积分最多保留两位小数");
        // 抵扣固定为 10 积分抵 1 元，独立于后台设置的消费奖励。
        return pointsToUse.divide(BigDecimal.TEN, 2, RoundingMode.HALF_UP);
    }

    @Override
    public void applyPurchase(UserAccount buyer, UserAccount inviter, Product product, BigDecimal pointsToUse,
                       BigDecimal simulatedPayable, BigDecimal rewardRate, BigDecimal inviteRate,
                       List<PointsLedger> entries) {
        Long buyerId = buyer.getId();
        if (pointsToUse.signum() > 0) {
            buyer.setPoints(buyer.getPoints().subtract(pointsToUse));
            record(entries, buyerId, pointsToUse.negate(), "PURCHASE_SPEND", "抢购使用积分");
        }
        BigDecimal reward = simulatedPayable.multiply(rewardRate)
                .setScale(2, RoundingMode.HALF_UP);
        buyer.setPoints(buyer.getPoints().add(reward));
        record(entries, buyerId, reward, "PURCHASE_REWARD", "抢购奖励：" + product.getName());
        if (inviter != null && !inviter.isBanned()) {
            BigDecimal share = simulatedPayable.multiply(inviteRate)
                    .setScale(2, RoundingMode.HALF_UP);
            if (share.signum() > 0) {
                inviter.setPoints(inviter.getPoints().add(share));
                record(entries, inviter.getId(), share, "INVITE_REWARD", "邀请成员抢购奖励");
            }
        }
    }

    private void record(List<PointsLedger> entries, Long ownerId, BigDecimal amount, String type, String memo) {
        PointsLedger entry = new PointsLedger(); entry.setOwnerId(ownerId); entry.setChangeAmount(amount);
        entry.setChangeType(type); entry.setMemo(memo); entries.add(entry);
    }

    @Override
    public void saveBatch(List<PointsLedger> entries) {
        writer.insertLedger(entries);
        writer.updateBalances(entries);
    }
}
