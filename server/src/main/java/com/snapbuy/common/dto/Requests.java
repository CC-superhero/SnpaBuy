package com.snapbuy.common.dto;

import com.snapbuy.core.Codes.*;

import com.snapbuy.common.BusinessException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import java.time.temporal.ChronoUnit;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class Requests {
    private Requests() { }
    public record Id(@NotNull @com.snapbuy.common.RecordId String id) { }
    public record Target<T>(@NotNull @com.snapbuy.common.RecordId String id, @NotNull @Valid T data) { }
    public record Image(@NotBlank String filename) { }
    public record ProfileImage(@NotNull @com.snapbuy.common.RecordId String id, @NotBlank String filename) { }
    public record UserFilter(@com.snapbuy.common.RecordId String inviterId, String keyword, String nickname, String phone, AccountState status) {
        public UserFilter {
            keyword = keyword == null ? "" : keyword;
            nickname = nickname == null ? "" : nickname;
            phone = phone == null ? "" : phone;
        }
    }
    public record OrderFilter(@com.snapbuy.common.RecordId String orderId, OrderKind orderType, String productName,
                              Integer page, Integer size) {}
    public record AdminOrderFilter(String orderId, OrderKind orderType, String productName, String sellerNickname,
                                   Integer page, Integer size) {
        public AdminOrderFilter(String orderId, OrderKind orderType, String productName, String sellerNickname) {
            this(orderId, orderType, productName, sellerNickname, null, null);
        }
        public AdminOrderFilter {
            orderId = orderId == null ? "" : orderId.trim();
            productName = productName == null ? "" : productName.trim();
            sellerNickname = sellerNickname == null ? "" : sellerNickname.trim();
        }
    }
    public record Profile(String nickname, String fullName, String address, String bankCard,
                          String wechatCode, String alipayCode, String avatarUrl, String idCard) { }
    public record Purchase(String requestId, BigDecimal pointsToUse, @com.snapbuy.common.RecordId String couponId, BigDecimal expectedPrice, Integer quantity) {
        public Purchase(String requestId, BigDecimal pointsToUse, String couponId, BigDecimal expectedPrice) {
            this(requestId, pointsToUse, couponId, expectedPrice, 1);
        }
        public Purchase(String requestId, BigDecimal pointsToUse, String couponId) {
            this(requestId, pointsToUse, couponId, null, 1);
        }
    }
    public record CatalogFilter(String name, BigDecimal minPrice, BigDecimal maxPrice,
                                LocalDateTime saleStartFrom, LocalDateTime saleStartTo, SaleState status, Integer page) {
        public CatalogFilter {
            name = name == null ? "" : name.trim();
            page = page == null ? 1 : page;
            if (saleStartFrom != null) saleStartFrom = saleStartFrom.truncatedTo(ChronoUnit.HOURS);
            if (saleStartTo != null) saleStartTo = saleStartTo.truncatedTo(ChronoUnit.HOURS).plusHours(1);
        }
        public void validate() {
            if (page < 1) throw new BusinessException("页码必须大于零");
            if ((minPrice != null && minPrice.signum() < 0) || (maxPrice != null && maxPrice.signum() < 0))
                throw new BusinessException("价格不能小于零");
            if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0)
                throw new BusinessException("最低价格不能高于最高价格");
            if (saleStartFrom != null && saleStartTo != null && !saleStartFrom.isBefore(saleStartTo))
                throw new BusinessException("开始时间不能晚于结束时间");
        }
    }
    public record WarehouseFilter(String name, StockState status, LocalDateTime createdFrom,
                                  LocalDateTime createdTo, Integer page, Integer size) {
        public WarehouseFilter {
            name = name == null ? "" : name.trim();
            page = page == null ? 1 : page;
            size = size == null ? 10 : Math.min(Math.max(size, 1), 50);
        }
        public void validate() {
            if (page < 1) throw new BusinessException("页码必须大于零");
            if (createdFrom != null && createdTo != null && createdFrom.isAfter(createdTo))
                throw new BusinessException("入库开始时间不能晚于结束时间");
        }
    }
    public record ProductForm(String name, String imageUrl, String description, BigDecimal price,
                              Integer quantity, LocalDateTime saleStartAt, Boolean online) { }
    public record Grant(BigDecimal amount, String memo) { }
    public record CouponGrant(BigDecimal amount) { }
    public record Transfer(@com.snapbuy.common.RecordId String targetUserId, Integer quantity, String reason) { }
    public record InventoryAdjustment(Integer quantity, String reason) { }
    public record Listing(BigDecimal price, RewardKind rewardType, Integer quantity) {
        public Listing(BigDecimal price, RewardKind rewardType) { this(price, rewardType, null); }
    }
    public record UserEdit(String phone, String newPassword, String nickname, String fullName, String address, String bankCard,
                           String wechatCode, String alipayCode, String avatarUrl, String idCard) { }
    public record BusinessSettings(BigDecimal purchasePointsPerYuan, BigDecimal invitePointsPerYuan,
                                   BigDecimal couponAmount) { }
}
