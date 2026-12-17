package com.armshop.arm.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import com.armshop.arm.model.Coupon;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CouponRequest(
        @NotBlank(message = "Coupon code is required")
        @Pattern(regexp = "^[A-Za-z0-9_-]{3,40}$",
                message = "Coupon code must be 3-40 letters, digits, '-' or '_'")
        String code,

        @Size(max = 255, message = "Description cannot exceed 255 characters")
        String description,

        @NotNull(message = "Discount type is required")
        Coupon.DiscountType discountType,

        @NotNull(message = "Discount value is required")
        @DecimalMin(value = "0.01", message = "Discount value must be greater than zero")
        BigDecimal discountValue,

        @DecimalMin(value = "0", message = "Minimum order amount cannot be negative")
        BigDecimal minOrderAmount,

        @Min(value = 1, message = "Maximum uses must be at least 1")
        Integer maxUses,

        LocalDateTime expiresAt,

        Boolean active) {

    @AssertTrue(message = "A percentage discount cannot exceed 100")
    public boolean isPercentageInRange() {
        return discountType != Coupon.DiscountType.PERCENTAGE
                || discountValue == null
                || discountValue.compareTo(BigDecimal.valueOf(100)) <= 0;
    }
}
