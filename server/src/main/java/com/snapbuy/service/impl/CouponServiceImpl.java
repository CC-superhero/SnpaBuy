package com.snapbuy.service.impl;

import com.snapbuy.common.BusinessException;
import com.snapbuy.dto.Requests;
import com.snapbuy.dto.Views;
import com.snapbuy.entity.Coupon;
import com.snapbuy.entity.UserAccount;
import com.snapbuy.repository.CouponRepository;
import com.snapbuy.repository.UserAccountRepository;
import com.snapbuy.service.ConfigService;
import com.snapbuy.service.CouponService;
import com.snapbuy.service.CurrentUserService;
import com.snapbuy.service.OperationLogService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CouponServiceImpl implements CouponService {
    private final CurrentUserService current;
    private final UserAccountRepository users;
    private final CouponRepository coupons;
    private final ConfigService config;
    private final OperationLogService logs;

    public CouponServiceImpl(CurrentUserService current, UserAccountRepository users, CouponRepository coupons,
                             ConfigService config, OperationLogService logs) {
        this.current = current;
        this.users = users;
        this.coupons = coupons;
        this.config = config;
        this.logs = logs;
    }

    @Override
    public List<Views.CouponView> coupons() {
        return coupons.findByOwnerIdOrderByCreatedAtDesc(current.current().getId()).stream()
                .map(c -> new Views.CouponView(c.getId(), c.getAmount(), c.isUsed(), c.getSource(), c.getCreatedAt())).toList();
    }

    @Override
    @Transactional
    public Views.CouponView grantCoupon(Long userId, Requests.CouponGrant request) {
        UserAccount actor = current.requireAdmin();
        UserAccount target = users.findById(userId).orElseThrow(() -> new BusinessException("用户不存在"));
        if (target.isDeleted()) throw new BusinessException("已注销账号不能接收优惠券");
        BigDecimal amount = request.amount() == null ? config.value("couponAmount", "50") : request.amount();
        if (amount.signum() <= 0) throw new BusinessException("优惠券面额需大于零");
        Coupon coupon = new Coupon(); coupon.setOwnerId(userId); coupon.setAmount(amount); coupon.setSource("ADMIN");
        coupons.save(coupon); logs.log(actor, userId, "发放优惠券", target.getNickname() + "，面额 ¥" + amount);
        return new Views.CouponView(coupon.getId(), coupon.getAmount(), false, coupon.getSource(), coupon.getCreatedAt());
    }

    @Override
    public void rewardListing(Long sellerId, BigDecimal fee) {
        Coupon reward = new Coupon();
        reward.setOwnerId(sellerId);
        reward.setAmount(fee);
        reward.setSource("LISTING_SALE_REWARD");
        coupons.insert(reward);
    }

    @Override
    public Map<Long, Coupon> loadBatch(List<Long> ids) {
        return ids.isEmpty() ? Map.of() : coupons.selectByIds(ids).stream()
                .collect(Collectors.toMap(Coupon::getId, c -> c));
    }

    @Override
    public BigDecimal discount(Coupon coupon, Long buyerId, BigDecimal totalPrice, BigDecimal pointsDiscount) {
        if (coupon == null) throw new BusinessException("优惠券不存在");
        if (!coupon.getOwnerId().equals(buyerId) || coupon.isUsed()) throw new BusinessException("优惠券不可用");
        BigDecimal discount = coupon.getAmount().min(totalPrice);
        if (totalPrice.subtract(pointsDiscount).subtract(discount).compareTo(new BigDecimal("1000")) <= 0)
            throw new BusinessException("使用优惠券后实际支付金额需超过 1000 元");
        return discount;
    }

    @Override
    public void redeemBatch(List<Long> ids) {
        if (!ids.isEmpty() && coupons.redeem(ids) != ids.size())
            throw new org.springframework.dao.OptimisticLockingFailureException("优惠券已被使用");
    }
}
