package com.armshop.arm.service.pricing;

import com.armshop.arm.model.Coupon;

import java.math.BigDecimal;
import java.util.List;

public record PriceBreakdown(
        List<PricedLine> lines,
        BigDecimal subtotal,
        BigDecimal discountAmount,
        Coupon appliedCoupon,
        ShippingZone shippingZone,
        BigDecimal shippingFee,
        BigDecimal taxRate,
        BigDecimal taxAmount,
        BigDecimal total) {

    public String couponCode() {
        return appliedCoupon != null ? appliedCoupon.getCode() : null;
    }

    public int itemCount() {
        return lines.stream().mapToInt(PricedLine::quantity).sum();
    }
}
