package com.snapbuy.common.dto;

import com.snapbuy.core.Codes.*;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class Views {
    private Views() { }
    public record UploadedImageView(String url) { }
    public record ProductView(String id, String name, String imageUrl, String description, BigDecimal price,
                              int totalQuantity, int remainingQuantity, LocalDateTime saleStartAt,
                              boolean online, SaleState saleStatus) { }
    public record StorefrontPage(List<ProductView> items, List<ProductView> featured, LocalDateTime nextStart, int page,
                                 int size, long totalElements, int totalPages) { }
    public record MarketPage(List<InventoryView> items, int page, int size, long totalElements, int totalPages) { }
    public record WarehousePage(List<WarehouseItem> items, int page, int size, long totalElements, int totalPages) { }
    public record WarehouseItem(String id, String ownerId, String productId, String productName, String imageUrl,
                                BigDecimal purchasePrice, BigDecimal listingPrice, int quantity,
                                StockState status, boolean online, LocalDateTime createdAt, LocalDateTime listedAt,
                                LocalDateTime updatedAt, String sellerNickname, String sellerPhone, OrderKind orderType,
                                Origin sourceType) { }
    public record InventoryView(String id, String ownerId, String productId, String productName, String imageUrl,
                                BigDecimal purchasePrice, BigDecimal listingPrice, int quantity,
                                StockState status, boolean online, LocalDateTime createdAt, LocalDateTime listedAt,
                                LocalDateTime updatedAt, String sellerNickname) { }
    public record PurchaseView(String inventoryId, String productId, String productName, String imageUrl,
                               BigDecimal originalPrice, BigDecimal discount, BigDecimal simulatedPayable,
                               BigDecimal pointsBalance, String notice, int quantity) {
        public PurchaseView(String inventoryId, String productId, String productName, String imageUrl,
                            BigDecimal originalPrice, BigDecimal discount, BigDecimal simulatedPayable,
                            BigDecimal pointsBalance, String notice) {
            this(inventoryId, productId, productName, imageUrl, originalPrice, discount, simulatedPayable,
                    pointsBalance, notice, 1);
        }
    }
    public record CouponView(String id, BigDecimal amount, boolean used, CouponOrigin source, LocalDateTime createdAt) { }
    public record LedgerView(String id, BigDecimal changeAmount, PointKind changeType, String memo, LocalDateTime createdAt) { }
    public record NoticeView(String id, String title, String content, boolean read, LocalDateTime createdAt) { }
    public record OrderPage<T>(List<T> items, long page, long size, long totalElements, long totalPages) {}
    public record OrderView(@JsonFormat(shape = JsonFormat.Shape.STRING) String id, OrderKind orderType, String buyerId, String buyerNickname, String buyerPhone,
                            String sellerId, String sellerNickname, String sellerPhone,
                            String productName, String imageUrl, int quantity,
                            BigDecimal amount, BigDecimal pointsDiscount, BigDecimal couponDiscount,
                            BigDecimal simulatedPaid, LocalDateTime createdAt) { }
    public record AdminOrderView(@JsonFormat(shape = JsonFormat.Shape.STRING) String id, OrderKind orderType, String buyerId, String buyerNickname, String buyerPhone,
                                 String sellerId, String sellerNickname, String sellerPhone,
                                 String productName, String imageUrl, int quantity, BigDecimal amount,
                                 BigDecimal pointsDiscount, BigDecimal couponDiscount,
                                 BigDecimal simulatedPaid, LocalDateTime createdAt) { }
    public record SettingsView(BigDecimal purchasePointsPerYuan, BigDecimal invitePointsPerYuan,
                               BigDecimal couponAmount) { }
    public record Dashboard(long users, long bannedUsers, long products, long onSaleProducts,
                            long inventoryItems, BigDecimal pointsIssued, BigDecimal consumptionTotal) { }
    public record DashboardDay(LocalDate day, BigDecimal spending, long soldQuantity) { }
    public record UserSpending(String userId, String nickname, String phone, BigDecimal totalPaid) { }
    public record UserComposition(long totalUsers, long activeUsers, long bannedUsers, long deletedUsers) { }
    public record DashboardAnalytics(List<DashboardDay> lastSevenDays, List<UserSpending> spendingRanking,
                                     UserComposition userComposition) { }
    public record OperationView(String id, int targetType, String targetId, String operatorName, AuditAction action, String detail, LocalDateTime createdAt) { }
}
