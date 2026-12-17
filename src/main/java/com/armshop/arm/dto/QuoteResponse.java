package com.armshop.arm.dto;

import java.math.BigDecimal;
import java.util.List;

public record QuoteResponse(
        List<Line> lines,
        BigDecimal subtotal,
        BigDecimal discountAmount,
        String couponCode,
        String shippingZone,
        BigDecimal shippingFee,
        BigDecimal taxRate,
        BigDecimal taxAmount,
        BigDecimal total,
        String currency,
        BigDecimal displayTotal,
        String displayCurrency) {

    public record Line(
            Long productId,
            String productName,
            BigDecimal unitPrice,
            int quantity,
            BigDecimal lineTotal) {
    }
}
