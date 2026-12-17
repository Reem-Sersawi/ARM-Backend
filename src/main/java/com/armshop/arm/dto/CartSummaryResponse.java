package com.armshop.arm.dto;

import java.math.BigDecimal;
import java.util.List;

public record CartSummaryResponse(
        List<CartItemResponse> items,
        int itemCount,
        BigDecimal subtotal,
        String currency,
        BigDecimal displaySubtotal,
        String displayCurrency) {
}
