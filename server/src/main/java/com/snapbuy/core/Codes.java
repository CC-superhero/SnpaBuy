package com.snapbuy.core;

import com.baomidou.mybatisplus.annotation.IEnum;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.databind.JsonNode;

public final class Codes {
    private Codes() {}

    private static <T extends IEnum<Integer>> T parse(T[] values, JsonNode code) {
        if (code.isIntegralNumber() && code.canConvertToInt()) {
            for (var value : values) if (value.getValue() == code.intValue()) return value;
        }
        throw new IllegalArgumentException("业务类型码无效");
    }

    public enum OrderKind implements IEnum<Integer> {
        FLASH_SALE(1), MARKETPLACE(2), LEGACY(99);
        private final int code;
        OrderKind(int code) { this.code = code; }
        @JsonValue public Integer getValue() { return code; }
        @JsonCreator public static OrderKind from(JsonNode code) { return parse(values(), code); }
    }

    public enum Origin implements IEnum<Integer> {
        FLASH_SALE(1), MARKETPLACE(2), TRANSFER(3), LEGACY(99);
        private final int code;
        Origin(int code) { this.code = code; }
        @JsonValue public Integer getValue() { return code; }
        @JsonCreator public static Origin from(JsonNode code) { return parse(values(), code); }
    }

    public enum StockState implements IEnum<Integer> {
        OWNED(1), LISTED(2), REMOVED(3);
        private final int code;
        StockState(int code) { this.code = code; }
        @JsonValue public Integer getValue() { return code; }
        @JsonCreator public static StockState from(JsonNode code) { return parse(values(), code); }
    }

    public enum PayState implements IEnum<Integer> {
        PENDING(1), PAID(2), CANCELLED(3), EXPIRED(4);
        private final int code;
        PayState(int code) { this.code = code; }
        @JsonValue public Integer getValue() { return code; }
        @JsonCreator public static PayState from(JsonNode code) { return parse(values(), code); }
    }

    public enum RewardKind implements IEnum<Integer> {
        POINTS(1), COUPON(2);
        private final int code;
        RewardKind(int code) { this.code = code; }
        @JsonValue public Integer getValue() { return code; }
        @JsonCreator public static RewardKind from(JsonNode code) { return parse(values(), code); }
    }

    public enum CouponOrigin implements IEnum<Integer> {
        ADMIN(1), LISTING_SALE_REWARD(2);
        private final int code;
        CouponOrigin(int code) { this.code = code; }
        @JsonValue public Integer getValue() { return code; }
        @JsonCreator public static CouponOrigin from(JsonNode code) { return parse(values(), code); }
    }

    public enum PointKind implements IEnum<Integer> {
        PURCHASE_SPEND(1), PURCHASE_REWARD(2), INVITE_REWARD(3), ADMIN_GRANT(4), LISTING_SALE_REWARD(5), PAYMENT_HOLD(6), PAYMENT_RELEASE(7), LISTING_FEE_RETURN(99);
        private final int code;
        PointKind(int code) { this.code = code; }
        @JsonValue public Integer getValue() { return code; }
        @JsonCreator public static PointKind from(JsonNode code) { return parse(values(), code); }
    }

    public enum SaleState implements IEnum<Integer> {
        SCHEDULED(1), ON_SALE(2), SOLD_OUT(3), OFFLINE(4);
        private final int code;
        SaleState(int code) { this.code = code; }
        @JsonValue public Integer getValue() { return code; }
        @JsonCreator public static SaleState from(JsonNode code) { return parse(values(), code); }
    }

    public enum AccountState implements IEnum<Integer> {
        ACTIVE(1), BANNED(2), DELETED(3);
        private final int code;
        AccountState(int code) { this.code = code; }
        @JsonValue public Integer getValue() { return code; }
        @JsonCreator public static AccountState from(JsonNode code) { return parse(values(), code); }
    }

    public enum AuditAction implements IEnum<Integer> {
        EDIT_USER(1, 1),
        BAN(2, 1),
        ACTIVATE(3, 1),
        CLOSE_USER(4, 1),
        POINTS(5, 1),
        COUPON(6, 1),
        CREATE_PRODUCT(11, 2),
        EDIT_PRODUCT(12, 2),
        DELETE_PRODUCT(13, 2),
        PUBLISH(14, 2),
        UNPUBLISH(15, 2),
        TRANSFER(21, 3),
        ADJUST(22, 3),
        LIST(23, 3),
        UNLIST(24, 3),
        REMOVE(25, 3),
        SETTINGS(31, 4),
        ROLE(32, 5),
        MENU(33, 6),
        GRANT(34, 5),
        ASSIGN(35, 1),
        REVOKE(36, 1);

        private final int code;
        private final int targetType;
        AuditAction(int code, int targetType) { this.code = code; this.targetType = targetType; }
        @JsonValue public Integer getValue() { return code; }
        public int targetType() { return targetType; }
    }
}
