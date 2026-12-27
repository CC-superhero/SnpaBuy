package com.snapbuy.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class Views {
    private Views() { }
    public record UploadedImageView(String url) { }
    public record ProductView(Long id, String name, String imageUrl, String description, BigDecimal price,
                              int totalQuantity, int remainingQuantity, LocalDateTime saleStartAt,
                              boolean online, String saleStatus) { }
    public record StorefrontPage(List<ProductView> items, List<ProductView> featured, LocalDateTime nextStart, int page,
                                 int size, long totalElements, int totalPages) { }
    public record MarketPage(List<InventoryView> items, int page, int size, long totalElements, int totalPages) { }
    public record WarehousePage(List<WarehouseItem> items, int page, int size, long totalElements, int totalPages) { }
    public record WarehouseItem(Long id, Long ownerId, Long productId, String productName, String imageUrl,
                                BigDecimal purchasePrice, BigDecimal listingPrice, int quantity,
                                String status, boolean online, LocalDateTime createdAt, LocalDateTime listedAt,
                                LocalDateTime updatedAt, String sellerNickname, String sellerPhone, String orderType,
                                String sourceType) { }
    public record InventoryView(Long id, Long ownerId, Long productId, String productName, String imageUrl,
                                BigDecimal purchasePrice, BigDecimal listingPrice, int quantity,
                                String status, boolean online, LocalDateTime createdAt, LocalDateTime listedAt,
                                LocalDateTime updatedAt, String sellerNickname) { }
    public record PurchaseView(Long inventoryId, Long productId, String productName, String imageUrl,
                               BigDecimal originalPrice, BigDecimal discount, BigDecimal simulatedPayable,
                               BigDecimal pointsBalance, String notice, int quantity) {
        public PurchaseView(Long inventoryId, Long productId, String productName, String imageUrl,
                            BigDecimal originalPrice, BigDecimal discount, BigDecimal simulatedPayable,
                            BigDecimal pointsBalance, String notice) {
            this(inventoryId, productId, productName, imageUrl, originalPrice, discount, simulatedPayable,
                    pointsBalance, notice, 1);
        }
    }
    public record CouponView(Long id, BigDecimal amount, boolean used, String source, LocalDateTime createdAt) { }
    public record LedgerView(Long id, BigDecimal changeAmount, String changeType, String memo, LocalDateTime createdAt) { }
    public record NoticeView(Long id, String title, String content, boolean read, LocalDateTime createdAt) { }
    public record OrderView(@JsonFormat(shape = JsonFormat.Shape.STRING) Long id, String orderType, Long buyerId, String buyerNickname, String buyerPhone,
                            Long sellerId, String sellerNickname, String sellerPhone,
                            String productName, String imageUrl, int quantity,
                            BigDecimal amount, BigDecimal pointsDiscount, BigDecimal couponDiscount,
                            BigDecimal simulatedPaid, LocalDateTime createdAt) { }
    public record AdminOrderView(@JsonFormat(shape = JsonFormat.Shape.STRING) Long id, String orderType, Long buyerId, String buyerNickname, String buyerPhone,
                                 Long sellerId, String sellerNickname, String sellerPhone,
                                 String productName, String imageUrl, int quantity, BigDecimal amount,
                                 BigDecimal pointsDiscount, BigDecimal couponDiscount,
                                 BigDecimal simulatedPaid, LocalDateTime createdAt) { }
    public record SettingsView(BigDecimal purchasePointsPerYuan, BigDecimal invitePointsPerYuan,
                               BigDecimal couponAmount) { }
    public record Dashboard(long users, long bannedUsers, long products, long onSaleProducts,
                            long inventoryItems, BigDecimal pointsIssued, BigDecimal consumptionTotal) { }
    public record DashboardDay(LocalDate day, BigDecimal spending, long soldQuantity) { }
    public record UserSpending(Long userId, String nickname, String phone, BigDecimal totalPaid) { }
    public record UserComposition(long totalUsers, long activeUsers, long bannedUsers) { }
    public record DashboardAnalytics(List<DashboardDay> lastSevenDays, List<UserSpending> spendingRanking,
                                     UserComposition userComposition) { }
    public record OperationView(Long id, Long targetId, String operatorName, String action, String detail, LocalDateTime createdAt) { }
}
