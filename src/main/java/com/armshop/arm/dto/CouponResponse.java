package com.armshop.arm.dto;

import com.armshop.arm.model.Coupon;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CouponResponse(
        Long id,
        String code,
        String description,
        Coupon.DiscountType discountType,
        BigDecimal discountValue,
        BigDecimal minOrderAmount,
        Integer maxUses,
        int usedCount,
        LocalDateTime expiresAt,
        boolean active,
        LocalDateTime createdAt) {

    public static CouponResponse from(Coupon coupon) {
        return new CouponResponse(
                coupon.getId(),
                coupon.getCode(),
                coupon.getDescription(),
                coupon.getDiscountType(),
                coupon.getDiscountValue(),
                coupon.getMinOrderAmount(),
                coupon.getMaxUses(),
                coupon.getUsedCount(),
                coupon.getExpiresAt(),
                coupon.isActive(),
                coupon.getCreatedAt());
    }
}
