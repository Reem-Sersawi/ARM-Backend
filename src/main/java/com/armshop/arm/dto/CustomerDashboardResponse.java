package com.armshop.arm.dto;

import java.math.BigDecimal;

public record CustomerDashboardResponse(
        long totalOrders,
        BigDecimal totalSpent,
        String currency,
        BigDecimal displayTotalSpent,
        String displayCurrency,
        long wishlistItems,
        long cartItems,
        String lastOrderStatus) {
}
